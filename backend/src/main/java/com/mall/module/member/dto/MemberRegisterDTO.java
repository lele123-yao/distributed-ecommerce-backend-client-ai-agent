package com.mall.module.member.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 会员注册请求：password 为 RSA 加密后的 Base64 字符串
 */
@Data
public class MemberRegisterDTO {

    @NotBlank(message = "请输入会员账号")
    @Size(min = 4, max = 20, message = "账号长度为 4-20 位")
    private String username;

    @NotBlank(message = "请输入密码")
    private String password;

    private String nickname;

    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;
}
