package com.mall.config;

import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.mall.config.properties.MallDataSourceProperties;
import com.zaxxer.hikari.HikariDataSource;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;

/**
 * 运营主库数据源配置
 * 商品、分类、品牌、字典、优惠券、秒杀、会员等业务表都位于 mall_admin
 */
@Configuration
@MapperScan(
        basePackages = {
                "com.mall.module.auth.mapper",
                "com.mall.module.brand.mapper",
                "com.mall.module.category.mapper",
                "com.mall.module.dict.mapper",
                "com.mall.module.product.mapper",
                "com.mall.module.coupon.mapper",
                "com.mall.module.seckill.mapper",
                "com.mall.module.member.mapper",
                "com.mall.module.cart.mapper"
        },
        sqlSessionFactoryRef = "masterSqlSessionFactory",
        sqlSessionTemplateRef = "masterSqlSessionTemplate"
)
public class MasterDataSourceConfig {

    @Primary
    @Bean(name = "masterDataSource")
    public DataSource masterDataSource(MallDataSourceProperties properties) {
        HikariDataSource ds = properties.getMaster().build();
        ds.setPoolName("mall-master-pool");
        return ds;
    }

    @Primary
    @Bean(name = "masterSqlSessionFactory")
    public SqlSessionFactory masterSqlSessionFactory(@Qualifier("masterDataSource") DataSource dataSource,
                                                     GlobalConfig globalConfig) throws Exception {
        MybatisSqlSessionFactoryBean factory = MybatisPlusConfig.buildFactory(dataSource, globalConfig);
        return factory.getObject();
    }

    @Primary
    @Bean(name = "masterSqlSessionTemplate")
    public SqlSessionTemplate masterSqlSessionTemplate(@Qualifier("masterSqlSessionFactory") SqlSessionFactory factory) {
        return new SqlSessionTemplate(factory);
    }

    @Primary
    @Bean(name = "masterTransactionManager")
    public PlatformTransactionManager masterTransactionManager(@Qualifier("masterDataSource") DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }
}
