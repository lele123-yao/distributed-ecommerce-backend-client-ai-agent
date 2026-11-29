package com.mall.security;

import com.mall.common.exception.BusinessException;
import com.mall.config.properties.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 生成与解析
 */
@Component
public class JwtTokenProvider {

    /** Token 中标识用户类型的 claim：admin 运营后台 / user C 端会员 */
    public static final String CLAIM_USER_TYPE = "ut";
    public static final String USER_TYPE_ADMIN = "admin";
    public static final String USER_TYPE_USER = "user";

    private final JwtProperties jwtProperties;
    private final SecretKey secretKey;

    public JwtTokenProvider(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
        this.secretKey = Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 生成 Token，jti 用于 Redis 登录态校验与黑名单
     * userType 区分运营后台（admin）与 C 端会员（user），过滤器据此加载不同用户表
     */
    public String createToken(Long userId, String username, String jti, String userType) {
        Date now = new Date();
        Date expireAt = new Date(now.getTime() + jwtProperties.getExpireMinutes() * 60 * 1000);
        return Jwts.builder()
                .id(jti)
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim(CLAIM_USER_TYPE, userType)
                .issuedAt(now)
                .expiration(expireAt)
                .signWith(secretKey)
                .compact();
    }

    /**
     * 解析 Token，签名不正确/已过期都会抛异常
     */
    public Claims parse(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (Exception e) {
            throw new BusinessException(401, "登录状态已失效，请重新登录");
        }
    }

    public long getExpireSeconds() {
        return jwtProperties.getExpireMinutes() * 60;
    }

    public String getHeader() {
        return jwtProperties.getHeader();
    }

    public String getPrefix() {
        return jwtProperties.getPrefix();
    }
}
