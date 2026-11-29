package com.mall.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mall.module.order.entity.MallOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 订单 Mapper：绑定 ShardingSphere 逻辑数据源，SQL 中的 t_order 会被自动路由到物理分片
 */
@Mapper
public interface OrderMapper extends BaseMapper<MallOrder> {

    /**
     * 注意：分片场景下聚合函数必须“裸写” SUM(...)，
     * 不能用 IFNULL(SUM(...)) 包裹，否则 ShardingSphere 无法识别为聚合列，
     * 会把 8 个分片的结果原样返回（8 行），导致 selectOne 报 TooManyResultsException。
     */
    @Select("SELECT SUM(pay_amount) FROM t_order WHERE status IN (1, 3)")
    BigDecimal sumPaidAmount();

    /**
     * 按订单状态分组统计，ShardingSphere 会合并 8 个分片的结果
     */
    @Select("SELECT status, COUNT(*) AS cnt FROM t_order GROUP BY status")
    List<Map<String, Object>> countGroupByStatus();

    /**
     * 统计某个会员在活动时间范围内购买某商品的秒杀数量（用于限购校验）
     */
    @Select("SELECT SUM(quantity) FROM t_order WHERE user_id = #{userId} AND product_id = #{productId} "
            + "AND order_type = 2 AND create_time >= #{startTime} AND status <> 2")
    Integer countSeckillQuantity(@Param("userId") Long userId,
                                 @Param("productId") Long productId,
                                 @Param("startTime") java.time.LocalDateTime startTime);
}
