package com.mall.module.auth.vo;

import lombok.Builder;
import lombok.Data;

/**
 * 登录成功返回
 */
@Data
@Builder
public class LoginVO {

    private String token;
    private String tokenPrefix;
    private Long expireIn;
    private Long userId;
    private String username;
    private String nickname;
    private String avatar;
    private String role;
    private String loginIp;
    private String loginLocation;
    /** 用户类型：admin 运营后台 / user C 端会员 */
    private String userType;
}
