package com.mall.module.order.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * C 端下单请求：支持「立即购买」与「购物车结算」两种方式
 */
@Data
public class MallOrderCreateDTO {

    /** 收货地址ID（必填） */
    @NotNull(message = "请选择收货地址")
    private Long addressId;

    /** 立即购买：商品ID */
    private Long productId;

    @Min(value = 1, message = "购买数量至少为 1")
    private Integer quantity = 1;

    /** 购物车结算：勾选的购物车条目ID */
    private List<Long> cartIds;

    /** 使用的优惠券（可选，作用于金额最高的一件商品） */
    private Long couponId;

    private String remark;
}
