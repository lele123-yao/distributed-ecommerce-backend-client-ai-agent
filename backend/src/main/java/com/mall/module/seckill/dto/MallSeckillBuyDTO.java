package com.mall.module.seckill.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * C 端秒杀抢购请求：收货信息由收货地址带出，不再手填
 */
@Data
public class MallSeckillBuyDTO {

    @Min(value = 1, message = "购买数量至少为 1")
    private Integer quantity = 1;

    @NotNull(message = "请选择收货地址")
    private Long addressId;
}
