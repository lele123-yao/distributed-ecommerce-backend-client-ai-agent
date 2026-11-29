package com.mall.module.seckill.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 秒杀下单请求
 */
@Data
public class SeckillBuyDTO {

    /** 参与秒杀的会员ID（同时是订单分片键） */
    @NotNull(message = "请选择会员")
    private Long memberId;

    @Min(value = 1, message = "购买数量至少为 1")
    private Integer quantity = 1;

    private String receiver;

    private String phone;

    private String address;
}
