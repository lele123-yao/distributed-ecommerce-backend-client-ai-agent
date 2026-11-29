package com.mall.module.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单（逻辑表 t_order，物理表由 ShardingSphere 路由到 2 库 8 表）
 */
@Data
@TableName("t_order")
public class MallOrder {

    /**
     * 雪花ID
     * 雪花ID为 19 位长整型，超出 JavaScript Number 的安全整数范围（2^53-1），
     * 必须序列化为字符串，否则前端会丢失精度导致订单详情/支付/关单查不到订单
     */
    @JsonSerialize(using = ToStringSerializer.class)
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String orderNo;

    /** 分片键：下单用户ID */
    private Long userId;

    private String memberNickname;

    private Long productId;

    private String productName;

    private String productImage;

    private Integer quantity;

    private BigDecimal unitPrice;

    private BigDecimal totalAmount;

    private BigDecimal discountAmount;

    private BigDecimal payAmount;

    private Long couponId;

    /** 0 待支付 1 已支付 2 已关闭 3 已完成 4 已发货 */
    private Integer status;

    /** 1 普通订单 2 秒杀订单 */
    private Integer orderType;

    private String receiver;

    private String phone;

    private String address;

    private String remark;

    /** 物流单号（运营发货时填写） */
    private String trackingNo;

    /** 发货时间 */
    private LocalDateTime shipTime;

    private LocalDateTime payTime;

    private LocalDateTime closeTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
