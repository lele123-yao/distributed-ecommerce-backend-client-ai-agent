package com.mall.config.sharding;

import org.apache.shardingsphere.sharding.api.sharding.standard.PreciseShardingValue;
import org.apache.shardingsphere.sharding.api.sharding.standard.RangeShardingValue;
import org.apache.shardingsphere.sharding.api.sharding.standard.StandardShardingAlgorithm;

import java.util.Collection;
import java.util.Properties;

/**
 * 订单分库算法：db = user_id % 2
 * 共 2 个订单库
 */
public class OrderDatabaseShardingAlgorithm implements StandardShardingAlgorithm<Long> {

    @Override
    public String doSharding(Collection<String> availableTargetNames, PreciseShardingValue<Long> shardingValue) {
        long userId = shardingValue.getValue();
        String target = "ds" + Math.floorMod(userId, 2);
        return availableTargetNames.stream()
                .filter(target::equals)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("没有匹配的订单数据库：" + target));
    }

    @Override
    public Collection<String> doSharding(Collection<String> availableTargetNames, RangeShardingValue<Long> shardingValue) {
        // 范围查询（如按时间统计）需要广播到所有库，由 ShardingSphere 合并结果
        return availableTargetNames;
    }

    @Override
    public void init(Properties props) {
        // 无需初始化参数
    }

    @Override
    public String getType() {
        return "ORDER_DATABASE";
    }
}
