package com.mall.config.sharding;

import org.apache.shardingsphere.sharding.api.sharding.standard.PreciseShardingValue;
import org.apache.shardingsphere.sharding.api.sharding.standard.RangeShardingValue;
import org.apache.shardingsphere.sharding.api.sharding.standard.StandardShardingAlgorithm;

import java.util.Collection;
import java.util.Properties;

/**
 * 订单分表算法：table = (user_id % 8) / 2
 * 每个库 4 张表，2 库共 8 个分片，保证 8 张表均匀分布
 * 例：user_id = 6 -> db0.t_order_3；user_id = 7 -> db1.t_order_3
 */
public class OrderTableShardingAlgorithm implements StandardShardingAlgorithm<Long> {

    @Override
    public String doSharding(Collection<String> availableTargetNames, PreciseShardingValue<Long> shardingValue) {
        long userId = shardingValue.getValue();
        String target = "t_order_" + (Math.floorMod(userId, 8) / 2);
        return availableTargetNames.stream()
                .filter(target::equals)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("没有匹配的订单表：" + target));
    }

    @Override
    public Collection<String> doSharding(Collection<String> availableTargetNames, RangeShardingValue<Long> shardingValue) {
        return availableTargetNames;
    }

    @Override
    public void init(Properties props) {
    }

    @Override
    public String getType() {
        return "ORDER_TABLE";
    }
}
