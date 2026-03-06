package com.luizandre.erp.config;

import com.luizandre.erp.tenant.RlsDataSource;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

import javax.sql.DataSource;

@Configuration
public class DataSourceConfig {

    // --- TENANT (web) ---
    @Bean(name = "tenantHikari")
    @ConfigurationProperties("spring.datasource")
    public HikariDataSource tenantHikari() {
        return new HikariDataSource();
    }

    @Bean(name = "tenantDataSource")
    @Primary // ✅ somente este é primary
    public DataSource tenantDataSource(@Qualifier("tenantHikari") DataSource ds) {
        return new RlsDataSource(ds);
    }

    @Bean(name = "tenantTx")
    public DataSourceTransactionManager tenantTx(@Qualifier("tenantDataSource") DataSource ds) {
        return new DataSourceTransactionManager(ds);
    }

    @Bean(name = "tenantJdbc")
    public JdbcTemplate tenantJdbc(@Qualifier("tenantDataSource") DataSource ds) {
        return new JdbcTemplate(ds);
    }

    // --- QUEUE (worker/fila) ---
    @Bean(name = "queueDataSource")
    @ConfigurationProperties("app.datasource.queue")
    public HikariDataSource queueDataSource() {
        return new HikariDataSource();
    }

    @Bean(name = "queueTx")
    public DataSourceTransactionManager queueTx(@Qualifier("queueDataSource") DataSource ds) {
        return new DataSourceTransactionManager(ds);
    }

    @Bean(name = "queueJdbc")
    public JdbcTemplate queueJdbc(@Qualifier("queueDataSource") DataSource ds) {
        return new JdbcTemplate(ds);
    }
}