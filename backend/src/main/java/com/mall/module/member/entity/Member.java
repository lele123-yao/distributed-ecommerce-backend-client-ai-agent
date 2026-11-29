package com.mall.module.member.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会员
 */
@Data
@TableName("member")
public class Member {

    @TableId(type = IdType.AUTO)
    private Long id;

    @NotBlank(message = "会员账号不能为空")
    private String username;

    /** BCrypt 登录密码，接口返回时忽略 */
    @JsonIgnore
    private String password;

    private String nickname;

    private String phone;

    private String avatar;

    /** 1 普通 2 白银 3 黄金 4 铂金 */
    private Integer level;

    private Integer points;

    private Integer status;

    private LocalDateTime registerTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    @JsonIgnore
    private Integer deleted;
}
