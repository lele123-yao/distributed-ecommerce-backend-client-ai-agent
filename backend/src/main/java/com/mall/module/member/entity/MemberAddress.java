package com.mall.module.member.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会员收货地址
 */
@Data
@TableName("member_address")
public class MemberAddress {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属会员ID */
    private Long userId;

    @NotBlank(message = "请输入收货人姓名")
    private String receiver;

    @NotBlank(message = "请输入联系电话")
    private String phone;

    private String province;

    private String city;

    private String district;

    @NotBlank(message = "请输入详细地址")
    private String detail;

    /** 是否默认地址 1是 0否 */
    private Integer isDefault;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    /**
     * 拼接完整地址，用于订单快照
     */
    public String fullAddress() {
        StringBuilder sb = new StringBuilder();
        if (province != null) {
            sb.append(province);
        }
        if (city != null) {
            sb.append(city);
        }
        if (district != null) {
            sb.append(district);
        }
        if (detail != null) {
            sb.append(detail);
        }
        return sb.toString();
    }
}
