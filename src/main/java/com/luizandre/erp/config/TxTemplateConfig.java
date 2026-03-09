package com.luizandre.erp.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
public class TxTemplateConfig {

    @Bean
    public TransactionTemplate tenantTxTemplate(@Qualifier("tenantTx") DataSourceTransactionManager tm) {
        return new TransactionTemplate(tm);
    }
}