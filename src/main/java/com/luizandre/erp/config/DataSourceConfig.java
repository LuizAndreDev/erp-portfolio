package com.luizandre.erp.config;

import com.luizandre.erp.tenant.RlsDataSource;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;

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
    @Primary
    public DataSource tenantDataSource(@Qualifier("tenantHikari") DataSource ds) {
        // 1) aplica RLS quando a conexão REAL for criada
        DataSource rls = new RlsDataSource(ds);

        // 2) garante que a conexão real só é obtida dentro da transação "ativa"
        return new LazyConnectionDataSourceProxy(rls);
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