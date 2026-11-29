package com.mall.security;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 登录用户信息，保存到 SecurityContextHolder 中
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser implements Serializable {

    private Long userId;
    private String username;
    private String nickname;
    private String avatar;
    private String role;
    private String tokenId;
    private String ipLocation;
    /** 用户类型：admin 运营后台 / user C 端会员 */
    private String userType;
}
