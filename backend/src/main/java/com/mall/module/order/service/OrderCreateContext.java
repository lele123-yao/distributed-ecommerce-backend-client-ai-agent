package com.mall.module.order.service;

import com.mall.module.order.entity.MallOrder;
import com.mall.module.product.entity.Product;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 下单本地事务上下文
 * 事务消息的 executeLocalTransaction 参数，携带创建订单所需的全部信息
 */
@Data
@AllArgsConstructor
public class OrderCreateContext {

    /** 待落库的订单（金额、优惠在此处最终计算） */
    private MallOrder order;

    /** 商品快照，用于校验库存并原子扣减 */
    private Product product;

    /** 订单原始总金额（未扣优惠） */
    private BigDecimal totalAmount;

    /** 使用的优惠券 ID */
    private Long couponId;
}
