package com.mall.module.seckill.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mall.module.seckill.entity.SeckillActivity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface SeckillMapper extends BaseMapper<SeckillActivity> {

    /**
     * 原子扣减秒杀库存：stock >= quantity 才扣减，数据库层兜底防超卖
     */
    @Update("UPDATE seckill_activity SET stock = stock - #{quantity}, sold = sold + #{quantity} "
            + "WHERE id = #{id} AND stock >= #{quantity}")
    int deductStock(@Param("id") Long id, @Param("quantity") Integer quantity);
}
