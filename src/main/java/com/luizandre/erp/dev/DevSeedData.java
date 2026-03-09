package com.luizandre.erp.dev;

import com.luizandre.erp.accounts.AccountService;
import com.luizandre.erp.tenant.TenantContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

@Component
@ConditionalOnProperty(prefix = "appdev.seed", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DevSeedData implements ApplicationRunner {

    private final String devUserId;
    private final AccountService accountService;
    private final TransactionTemplate tenantTxTemplate;

    public DevSeedData(
            @Value("${appdev.user-id:}") String devUserId,
            AccountService accountService,
            TransactionTemplate tenantTxTemplate // vamos criar esse bean já já
    ) {
        this.devUserId = devUserId;
        this.accountService = accountService;
        this.tenantTxTemplate = tenantTxTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (devUserId == null || devUserId.isBlank()) return;

        UUID uid = UUID.fromString(devUserId);
        TenantContext.set(uid);
        try {
            tenantTxTemplate.execute(status -> {
                if (accountService.list().isEmpty()) {
                    accountService.create("Conta principal");
                    accountService.create("Cartão de crédito");
                }
                return null;
            });
        } finally {
            TenantContext.clear();
        }
    }
}