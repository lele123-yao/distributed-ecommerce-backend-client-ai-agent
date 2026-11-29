package com.mall.module.coupon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mall.module.coupon.entity.Coupon;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CouponMapper extends BaseMapper<Coupon> {

    /**
     * 原子扣减库存：只有已领取数量小于发行总量时才成功，防止超发
     */
    @Update("UPDATE coupon SET received = received + 1 WHERE id = #{id} AND received < total")
    int increaseReceived(@Param("id") Long id);
}
