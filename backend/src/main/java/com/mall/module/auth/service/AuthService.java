package com.mall.module.auth.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mall.common.exception.BusinessException;
import com.mall.ip.IpLocationService;
import com.mall.module.auth.dto.LoginDTO;
import com.mall.module.auth.entity.SysUser;
import com.mall.module.auth.mapper.SysUserMapper;
import com.mall.module.auth.vo.LoginVO;
import com.mall.security.JwtTokenProvider;
import com.mall.security.LoginUser;
import com.mall.security.SecurityUtils;
import com.mall.security.TokenStore;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 登录认证业务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final TokenStore tokenStore;
    private final RsaService rsaService;
    private final IpLocationService ipLocationService;

    public LoginVO login(LoginDTO dto, HttpServletRequest request) {
        // 1. RSA 解密前端传来的密码
        String plainPassword = rsaService.decrypt(dto.getPassword());

        // 2. 查询用户并校验 BCrypt 密码
        SysUser user = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, dto.getUsername())
                .last("limit 1"));
        if (user == null || !passwordEncoder.matches(plainPassword, user.getPassword())) {
            throw new BusinessException("账号或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException("账号已被禁用，请联系管理员");
        }

        // 3. IP 属地解析（本地库优先，失败降级淘宝接口，异常不影响登录）
        String ip = ipLocationService.getClientIp(request);
        String location = ipLocationService.resolve(ip);

        user.setLastLoginIp(ip);
        user.setLastLoginLocation(location);
        user.setLastLoginTime(LocalDateTime.now());
        sysUserMapper.updateById(user);

        // 4. 生成 JWT，并将登录态写入 Redis（TTL 与 JWT 一致）
        String jti = IdUtil.fastSimpleUUID();
        String token = jwtTokenProvider.createToken(user.getId(), user.getUsername(), jti,
                JwtTokenProvider.USER_TYPE_ADMIN);
        long expireSeconds = jwtTokenProvider.getExpireSeconds();
        try {
            tokenStore.save(jti, user.getId(), expireSeconds);
        } catch (Exception e) {
            log.error("Redis 不可用，无法写入登录态", e);
            throw new BusinessException(503, "认证服务暂不可用，请稍后重试");
        }

        return LoginVO.builder()
                .token(token)
                .tokenPrefix("Bearer")
                .expireIn(expireSeconds)
                .userId(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .avatar(user.getAvatar())
                .role(user.getRole())
                .loginIp(ip)
                .loginLocation(location)
                .userType(JwtTokenProvider.USER_TYPE_ADMIN)
                .build();
    }

    /**
     * 主动登出：删除 Redis 登录态并写入黑名单，Token 立即失效
     */
    public void logout() {
        LoginUser loginUser = SecurityUtils.getLoginUser();
        if (loginUser == null) {
            return;
        }
        tokenStore.remove(loginUser.getTokenId());
        tokenStore.blacklist(loginUser.getTokenId(), jwtTokenProvider.getExpireSeconds());
    }

    public SysUser currentUser() {
        Long userId = SecurityUtils.getUserId();
        if (userId == null) {
            throw new BusinessException(401, "登录状态已失效，请重新登录");
        }
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(401, "用户不存在");
        }
        return user;
    }

    public void updateProfile(String nickname, String avatar) {
        SysUser user = currentUser();
        if (nickname != null && !nickname.isBlank()) {
            user.setNickname(nickname);
        }
        if (avatar != null) {
            user.setAvatar(avatar);
        }
        sysUserMapper.updateById(user);
    }
}
