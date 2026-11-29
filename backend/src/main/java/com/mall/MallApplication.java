package com.mall;

import com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration;
import org.springframework.ai.vectorstore.pgvector.autoconfigure.PgVectorStoreAutoConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 电商运营管理后台启动类
 * 说明：
 * 1. 数据源、MyBatis-Plus 由 com.mall.config 下的配置类手动装配（运营库 + ShardingSphere 订单库双数据源）；
 * 2. 排除 PgVectorStore 自动配置：避免它使用 MySQL 主数据源，向量库改为 PgVectorConfig 手动装配独立 PG 数据源。
 */
@SpringBootApplication(exclude = {MybatisPlusAutoConfiguration.class, PgVectorStoreAutoConfiguration.class})
public class MallApplication {

    public static void main(String[] args) {
        SpringApplication.run(MallApplication.class, args);
    }
}
