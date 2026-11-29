package com.mall.module.order.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 普通下单请求
 */
@Data
public class OrderCreateDTO {

    /** 下单会员ID（分片键） */
    @NotNull(message = "请选择下单会员")
    private Long memberId;

    @NotNull(message = "请选择商品")
    private Long productId;

    @Min(value = 1, message = "购买数量至少为 1")
    private Integer quantity = 1;

    /** 使用的优惠券（可选） */
    private Long couponId;

    private String receiver;

    private String phone;

    private String address;

    private String remark;
}
