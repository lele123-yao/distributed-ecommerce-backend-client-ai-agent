package com.mall.security;

import com.mall.common.Result;
import com.mall.common.ResultCode;
import com.mall.module.auth.entity.SysUser;
import com.mall.module.auth.service.SysUserService;
import com.mall.module.member.entity.Member;
import com.mall.module.member.mapper.MemberMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

/**
 * JWT 认证过滤器
 * 核心流程：
 * 1. 解析请求头 Token，校验签名与有效期；
 * 2. 校验 Redis 登录态（支持主动登出/踢人）；Redis 不可用时 fail-closed，直接拒绝请求；
 * 3. 校验通过后手动写入 SecurityContextHolder；
 * 4. 支持 @NoLogin 注解放行。
 */
@Slf4j
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    // /sse 与 /mcp/ 为商城内置 MCP Server 端点（SSE 连接 + 消息通道），仅供同进程 MCP Client 内部发现工具调用，无需登录态
    private static final String[] WHITE_LIST = {"/uploads/", "/error", "/favicon.ico", "/mcp/", "/sse"};

    private final JwtTokenProvider jwtTokenProvider;
    private final TokenStore tokenStore;
    private final SysUserService sysUserService;
    private final MemberMapper memberMapper;
    /**
     * 使用 ObjectProvider 延迟获取 HandlerMapping：
     * 避免 @Lazy 生成 CGLIB 代理导致 getHandler 这类 final 方法无法被拦截的问题
     */
    private final ObjectProvider<RequestMappingHandlerMapping> handlerMappingProvider;

    public JwtAuthFilter(JwtTokenProvider jwtTokenProvider,
                         TokenStore tokenStore,
                         SysUserService sysUserService,
                         MemberMapper memberMapper,
                         ObjectProvider<RequestMappingHandlerMapping> handlerMappingProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.tokenStore = tokenStore;
        this.sysUserService = sysUserService;
        this.memberMapper = memberMapper;
        this.handlerMappingProvider = handlerMappingProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String uri = request.getRequestURI();
        for (String white : WHITE_LIST) {
            if (uri.startsWith(white)) {
                chain.doFilter(request, response);
                return;
            }
        }

        // 读取 @NoLogin 注解，放行登录、获取公钥等接口
        boolean noLogin = isNoLogin(request);
        String token = resolveToken(request);

        if (!StringUtils.hasText(token)) {
            if (noLogin) {
                chain.doFilter(request, response);
                return;
            }
            writeError(response, ResultCode.UNAUTHORIZED);
            return;
        }

        try {
            Claims claims = jwtTokenProvider.parse(token);
            String jti = claims.getId();

            // Redis 登录态校验：Redis 故障时不再接受新请求（fail-closed）
            if (tokenStore.isBlacklisted(jti) || !tokenStore.isActive(jti)) {
                writeError(response, ResultCode.UNAUTHORIZED);
                return;
            }

            Long userId = Long.valueOf(claims.getSubject());
            String userType = claims.get(JwtTokenProvider.CLAIM_USER_TYPE, String.class);

            LoginUser loginUser;
            String role;
            if (JwtTokenProvider.USER_TYPE_USER.equals(userType)) {
                // C 端会员：加载 member 表，授予 ROLE_USER
                Member member = memberMapper.selectById(userId);
                if (member == null || member.getStatus() == null || member.getStatus() != 1) {
                    writeError(response, ResultCode.UNAUTHORIZED);
                    return;
                }
                role = "USER";
                loginUser = new LoginUser(member.getId(), member.getUsername(), member.getNickname(),
                        member.getAvatar(), role, jti, null, JwtTokenProvider.USER_TYPE_USER);
            } else {
                // 运营后台用户：加载 sys_user 表（旧 Token 无 ut 声明时按后台用户处理）
                SysUser user = sysUserService.getById(userId);
                if (user == null || user.getStatus() == null || user.getStatus() != 1) {
                    writeError(response, ResultCode.UNAUTHORIZED);
                    return;
                }
                role = user.getRole() == null ? "ADMIN" : user.getRole();
                loginUser = new LoginUser(user.getId(), user.getUsername(), user.getNickname(),
                        user.getAvatar(), role, jti, user.getLastLoginLocation(),
                        JwtTokenProvider.USER_TYPE_ADMIN);
            }

            List<SimpleGrantedAuthority> authorities = Collections.singletonList(
                    new SimpleGrantedAuthority("ROLE_" + role));
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(loginUser, null, authorities);
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (RedisConnectionFailureException e) {
            // Redis 不可用：JWT 不再被信任，防止无法登出的 Token 持续生效
            log.error("Redis 不可用，认证失败，拒绝请求：{}", uri);
            SecurityContextHolder.clearContext();
            writeError(response, ResultCode.CACHE_UNAVAILABLE);
            return;
        } catch (Exception e) {
            SecurityContextHolder.clearContext();
            if (noLogin) {
                chain.doFilter(request, response);
                return;
            }
            writeError(response, ResultCode.UNAUTHORIZED);
            return;
        }

        chain.doFilter(request, response);
    }

    private String resolveToken(HttpServletRequest request) {
        String value = request.getHeader(jwtTokenProvider.getHeader());
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String prefix = jwtTokenProvider.getPrefix();
        if (prefix != null && value.startsWith(prefix)) {
            return value.substring(prefix.length());
        }
        return value;
    }

    /**
     * 通过 HandlerMapping 找到目标 Controller 方法，判断是否存在 @NoLogin
     */
    private boolean isNoLogin(HttpServletRequest request) {
        try {
            RequestMappingHandlerMapping handlerMapping = handlerMappingProvider.getIfAvailable();
            if (handlerMapping == null) {
                return false;
            }
            HandlerExecutionChain chain = handlerMapping.getHandler(request);
            if (chain == null || !(chain.getHandler() instanceof HandlerMethod handlerMethod)) {
                return false;
            }
            return handlerMethod.hasMethodAnnotation(NoLogin.class)
                    || handlerMethod.getBeanType().isAnnotationPresent(NoLogin.class);
        } catch (Exception e) {
            // 解析 Handler 失败时按“需要登录”处理，避免越权放行
            log.warn("解析 @NoLogin 注解失败，uri={}，原因={}", request.getRequestURI(), e.getMessage());
            return false;
        }
    }

    private void writeError(HttpServletResponse response, ResultCode resultCode) throws IOException {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        Result<Void> result = Result.fail(resultCode);
        response.getWriter().write("{\"code\":" + result.getCode() + ",\"msg\":\"" + result.getMsg() + "\",\"data\":null}");
    }
}
