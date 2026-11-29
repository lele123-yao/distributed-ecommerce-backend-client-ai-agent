package com.mall.config.properties;

import com.zaxxer.hikari.HikariDataSource;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 数据源配置：运营库（master）+ 两个订单分库（ds0/ds1）
 */
@Data
@Component
@ConfigurationProperties(prefix = "mall.datasource")
public class MallDataSourceProperties {

    private Db master = new Db();
    private Db ds0 = new Db();
    private Db ds1 = new Db();

    @Data
    public static class Db {
        private String url;
        private String username;
        private String password;
        private String driverClassName = "com.mysql.cj.jdbc.Driver";
        private int maximumPoolSize = 12;
        private int minimumIdle = 2;
        private long connectionTimeout = 30000;
        private String poolName = "mall-pool";

        public HikariDataSource build() {
            HikariDataSource ds = new HikariDataSource();
            ds.setJdbcUrl(url);
            ds.setUsername(username);
            ds.setPassword(password);
            ds.setDriverClassName(driverClassName);
            ds.setMaximumPoolSize(maximumPoolSize);
            ds.setMinimumIdle(minimumIdle);
            ds.setConnectionTimeout(connectionTimeout);
            ds.setPoolName(poolName);
            return ds;
        }
    }
}
