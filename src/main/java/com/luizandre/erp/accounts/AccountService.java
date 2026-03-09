package com.luizandre.erp.accounts;

import com.luizandre.erp.tenant.TenantContext;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class AccountService {

    public record AccountRow(UUID id, String name, OffsetDateTime createdAt) {}

    private final JdbcTemplate tenantJdbc;
    private final String devEmail;

    public AccountService(
            @Qualifier("tenantJdbc") JdbcTemplate tenantJdbc,
            @Value("${appdev.email:dev@local}") String devEmail
    ) {
        this.tenantJdbc = tenantJdbc;
        this.devEmail = devEmail;
    }

    private UUID requireUserId() {
        UUID userId = TenantContext.get();
        if (userId == null) throw new IllegalStateException("TenantContext userId está nulo.");
        return userId;
    }

    @Transactional(transactionManager = "tenantTx")
    public void ensureUserExists() {
        UUID userId = requireUserId();
        tenantJdbc.update(
                "insert into app_user (id, email) values (?, ?) on conflict (id) do nothing",
                userId, devEmail
        );
    }

    @Transactional(transactionManager = "tenantTx", readOnly = true)
    public List<AccountRow> list() {
        return tenantJdbc.query(
                "select id, name, created_at from accounts order by created_at desc",
                (rs, i) -> new AccountRow(
                        UUID.fromString(rs.getString("id")),
                        rs.getString("name"),
                        rs.getObject("created_at", OffsetDateTime.class)
                )
        );
    }

    @Transactional(transactionManager = "tenantTx", readOnly = true)
    public Optional<AccountRow> find(UUID id) {
        try {
            AccountRow row = tenantJdbc.queryForObject(
                    "select id, name, created_at from accounts where id = ?",
                    (rs, i) -> new AccountRow(
                            UUID.fromString(rs.getString("id")),
                            rs.getString("name"),
                            rs.getObject("created_at", OffsetDateTime.class)
                    ),
                    id
            );
            return Optional.ofNullable(row);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Transactional(transactionManager = "tenantTx")
    public UUID create(String name) {
        ensureUserExists();
        UUID userId = requireUserId();
        UUID id = UUID.randomUUID();

        tenantJdbc.update(
                "insert into accounts (id, user_id, name) values (?, ?, ?)",
                id, userId, name
        );
        return id;
    }

    @Transactional(transactionManager = "tenantTx")
    public void update(UUID id, String name) {
        tenantJdbc.update(
                "update accounts set name = ? where id = ?",
                name, id
        );
    }

    @Transactional(transactionManager = "tenantTx")
    public void delete(UUID id) {
        tenantJdbc.update("delete from accounts where id = ?", id);
    }
}