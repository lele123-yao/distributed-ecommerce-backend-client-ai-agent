package com.mall.module.member.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mall.common.exception.BusinessException;
import com.mall.ip.IpLocationService;
import com.mall.module.auth.dto.LoginDTO;
import com.mall.module.auth.service.RsaService;
import com.mall.module.auth.vo.LoginVO;
import com.mall.module.member.dto.MemberRegisterDTO;
import com.mall.module.member.entity.Member;
import com.mall.module.member.mapper.MemberMapper;
import com.mall.security.JwtTokenProvider;
import com.mall.security.LoginUser;
import com.mall.security.SecurityUtils;
import com.mall.security.TokenStore;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * C 端会员登录认证
 * 与运营后台共用 JWT/Redis/BCrypt/IP 解析能力，但用户数据来自 member 表
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MemberAuthService {

    private final MemberMapper memberMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final TokenStore tokenStore;
    private final RsaService rsaService;
    private final IpLocationService ipLocationService;

    public LoginVO login(LoginDTO dto, HttpServletRequest request) {
        // 1. RSA 解密前端密码
        String plainPassword = rsaService.decrypt(dto.getPassword());

        // 2. 校验会员账号与 BCrypt 密码
        Member member = memberMapper.selectOne(new LambdaQueryWrapper<Member>()
                .eq(Member::getUsername, dto.getUsername())
                .last("limit 1"));
        if (member == null || !StringUtils.hasText(member.getPassword())
                || !passwordEncoder.matches(plainPassword, member.getPassword())) {
            throw new BusinessException("账号或密码错误");
        }
        if (member.getStatus() == null || member.getStatus() != 1) {
            throw new BusinessException("账号已被禁用，请联系客服");
        }
        return issueToken(member, request);
    }

    /**
     * 会员注册：密码 BCrypt 入库，注册成功直接登录
     */
    public LoginVO register(MemberRegisterDTO dto, HttpServletRequest request) {
        Member exist = memberMapper.selectOne(new LambdaQueryWrapper<Member>()
                .eq(Member::getUsername, dto.getUsername())
                .last("limit 1"));
        if (exist != null) {
            throw new BusinessException("该会员账号已存在");
        }
        String plainPassword = rsaService.decrypt(dto.getPassword());
        if (plainPassword.length() < 6 || plainPassword.length() > 20) {
            throw new BusinessException("密码长度为 6-20 位");
        }

        Member member = new Member();
        member.setUsername(dto.getUsername());
        member.setPassword(passwordEncoder.encode(plainPassword));
        member.setNickname(StringUtils.hasText(dto.getNickname()) ? dto.getNickname() : dto.getUsername());
        member.setPhone(dto.getPhone());
        member.setLevel(1);
        member.setPoints(0);
        member.setStatus(1);
        member.setRegisterTime(LocalDateTime.now());
        memberMapper.insert(member);
        log.info("会员注册成功：{}", member.getUsername());
        return issueToken(member, request);
    }

    /**
     * 生成 JWT 并写入 Redis 登录态
     */
    private LoginVO issueToken(Member member, HttpServletRequest request) {
        String ip = ipLocationService.getClientIp(request);
        String location = ipLocationService.resolve(ip);

        String jti = IdUtil.fastSimpleUUID();
        String token = jwtTokenProvider.createToken(member.getId(), member.getUsername(), jti,
                JwtTokenProvider.USER_TYPE_USER);
        long expireSeconds = jwtTokenProvider.getExpireSeconds();
        try {
            tokenStore.save(jti, member.getId(), expireSeconds);
        } catch (Exception e) {
            log.error("Redis 不可用，无法写入会员登录态", e);
            throw new BusinessException(503, "认证服务暂不可用，请稍后重试");
        }

        return LoginVO.builder()
                .token(token)
                .tokenPrefix("Bearer")
                .expireIn(expireSeconds)
                .userId(member.getId())
                .username(member.getUsername())
                .nickname(member.getNickname())
                .avatar(member.getAvatar())
                .role("USER")
                .loginIp(ip)
                .loginLocation(location)
                .userType(JwtTokenProvider.USER_TYPE_USER)
                .build();
    }

    public void logout() {
        LoginUser loginUser = SecurityUtils.getLoginUser();
        if (loginUser == null) {
            return;
        }
        tokenStore.remove(loginUser.getTokenId());
        tokenStore.blacklist(loginUser.getTokenId(), jwtTokenProvider.getExpireSeconds());
    }

    public Member currentMember() {
        Long memberId = SecurityUtils.getMemberId();
        if (memberId == null) {
            throw new BusinessException(401, "登录状态已失效，请重新登录");
        }
        Member member = memberMapper.selectById(memberId);
        if (member == null) {
            throw new BusinessException(401, "会员不存在");
        }
        return member;
    }

    /**
     * 修改会员昵称 / 手机号 / 头像
     */
    public void updateProfile(String nickname, String phone, String avatar) {
        Member member = currentMember();
        Member update = new Member();
        update.setId(member.getId());
        if (StringUtils.hasText(nickname)) {
            update.setNickname(nickname);
        }
        if (phone != null) {
            update.setPhone(phone);
        }
        if (avatar != null) {
            update.setAvatar(avatar);
        }
        memberMapper.updateById(update);
    }
}
