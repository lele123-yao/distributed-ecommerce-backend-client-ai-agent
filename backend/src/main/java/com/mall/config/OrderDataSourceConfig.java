package com.mall.config;

import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.mall.config.properties.MallDataSourceProperties;
import com.mall.config.sharding.OrderDatabaseShardingAlgorithm;
import com.mall.config.sharding.OrderTableShardingAlgorithm;
import com.zaxxer.hikari.HikariDataSource;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.shardingsphere.driver.api.ShardingSphereDataSourceFactory;
import org.apache.shardingsphere.sharding.api.config.ShardingRuleConfiguration;
import org.apache.shardingsphere.sharding.api.config.rule.ShardingTableRuleConfiguration;
import org.apache.shardingsphere.sharding.api.config.strategy.sharding.StandardShardingStrategyConfiguration;
import org.apache.shardingsphere.infra.algorithm.core.config.AlgorithmConfiguration;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * 订单库数据源配置：ShardingSphere 实现 2 库 × 4 表 = 8 个分片
 * 分片键：user_id
 *   - 分库：user_id % 2
 *   - 分表：(user_id % 8) / 2
 */
@Configuration
@MapperScan(
        basePackages = "com.mall.module.order.mapper",
        sqlSessionFactoryRef = "orderSqlSessionFactory",
        sqlSessionTemplateRef = "orderSqlSessionTemplate"
)
public class OrderDataSourceConfig {

    @Bean(name = "orderDs0")
    public DataSource orderDs0(MallDataSourceProperties properties) {
        HikariDataSource ds = properties.getDs0().build();
        ds.setPoolName("mall-order-ds0");
        return ds;
    }

    @Bean(name = "orderDs1")
    public DataSource orderDs1(MallDataSourceProperties properties) {
        HikariDataSource ds = properties.getDs1().build();
        ds.setPoolName("mall-order-ds1");
        return ds;
    }

    /**
     * ShardingSphere 逻辑数据源
     */
    @Bean(name = "shardingDataSource")
    public DataSource shardingDataSource(@Qualifier("orderDs0") DataSource ds0,
                                         @Qualifier("orderDs1") DataSource ds1) throws SQLException {
        Map<String, DataSource> dataSourceMap = new HashMap<>(4);
        dataSourceMap.put("ds0", ds0);
        dataSourceMap.put("ds1", ds1);

        ShardingTableRuleConfiguration tableRule =
                new ShardingTableRuleConfiguration("t_order", "ds0.t_order_${0..3},ds1.t_order_${0..3}");
        tableRule.setDatabaseShardingStrategy(
                new StandardShardingStrategyConfiguration("user_id", "orderDbAlgorithm"));
        tableRule.setTableShardingStrategy(
                new StandardShardingStrategyConfiguration("user_id", "orderTableAlgorithm"));

        // 自定义分片算法：使用 CLASS_BASED 方式注册（strategy=STANDARD 表示标准分片）
        Properties dbAlgorithmProps = new Properties();
        dbAlgorithmProps.setProperty("strategy", "STANDARD");
        dbAlgorithmProps.setProperty("algorithmClassName", OrderDatabaseShardingAlgorithm.class.getName());
        Properties tableAlgorithmProps = new Properties();
        tableAlgorithmProps.setProperty("strategy", "STANDARD");
        tableAlgorithmProps.setProperty("algorithmClassName", OrderTableShardingAlgorithm.class.getName());

        ShardingRuleConfiguration ruleConfiguration = new ShardingRuleConfiguration();
        ruleConfiguration.getTables().add(tableRule);
        ruleConfiguration.getShardingAlgorithms().put("orderDbAlgorithm",
                new AlgorithmConfiguration("CLASS_BASED", dbAlgorithmProps));
        ruleConfiguration.getShardingAlgorithms().put("orderTableAlgorithm",
                new AlgorithmConfiguration("CLASS_BASED", tableAlgorithmProps));

        Properties props = new Properties();
        props.setProperty("sql-show", "true");
        return ShardingSphereDataSourceFactory.createDataSource(
                dataSourceMap, List.of(ruleConfiguration), props);
    }

    @Bean(name = "orderSqlSessionFactory")
    public SqlSessionFactory orderSqlSessionFactory(@Qualifier("shardingDataSource") DataSource dataSource,
                                                    GlobalConfig globalConfig) throws Exception {
        MybatisSqlSessionFactoryBean factory = MybatisPlusConfig.buildFactory(dataSource, globalConfig);
        return factory.getObject();
    }

    @Bean(name = "orderSqlSessionTemplate")
    public SqlSessionTemplate orderSqlSessionTemplate(@Qualifier("orderSqlSessionFactory") SqlSessionFactory factory) {
        return new SqlSessionTemplate(factory);
    }

    @Bean(name = "orderTransactionManager")
    public PlatformTransactionManager orderTransactionManager(@Qualifier("shardingDataSource") DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }
}
