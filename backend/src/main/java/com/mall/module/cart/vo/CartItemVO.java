package com.mall.module.cart.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 购物车条目 + 商品快照
 */
@Data
public class CartItemVO {

    private Long id;

    private Long productId;

    private String productName;

    private String productImage;

    private BigDecimal price;

    private Integer stock;

    /** 商品状态 1上架 0下架 */
    private Integer status;

    private Integer quantity;

    /** 小计 = 单价 * 数量 */
    private BigDecimal amount;
}
