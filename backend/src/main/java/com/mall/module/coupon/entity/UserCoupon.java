package com.mall.module.coupon.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户领取优惠券记录
 */
@Data
@TableName("user_coupon")
public class UserCoupon {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long couponId;

    private Long memberId;

    private String couponName;

    private BigDecimal amount;

    private BigDecimal threshold;

    /** 0 未使用 1 已使用 2 已过期 */
    private Integer status;

    private LocalDateTime receiveTime;

    private LocalDateTime useTime;
}
