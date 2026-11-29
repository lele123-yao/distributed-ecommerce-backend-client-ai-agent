package com.mall.module.coupon.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券
 */
@Data
@TableName("coupon")
public class Coupon {

    @TableId(type = IdType.AUTO)
    private Long id;

    @NotBlank(message = "优惠券名称不能为空")
    private String name;

    /** 1 满减券 2 折扣券 */
    @NotNull(message = "请选择优惠券类型")
    private Integer type;

    private BigDecimal amount;

    private BigDecimal discount;

    private BigDecimal threshold;

    @NotNull(message = "发行总量不能为空")
    @Min(value = 1, message = "发行总量至少为 1")
    private Integer total;

    private Integer received;

    private Integer perLimit;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    /** 0 待上架 1 已上架 2 已下架 */
    private Integer status;

    /** 适用范围：0 全员可领 1 指定会员 */
    private Integer targetType;

    /** 指定会员ID，逗号分隔（targetType=1 时生效） */
    private String targetMemberIds;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    @JsonIgnore
    private Integer deleted;
}
