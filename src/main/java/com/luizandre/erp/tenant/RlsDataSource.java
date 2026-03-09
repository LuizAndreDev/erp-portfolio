package com.luizandre.erp.tenant;

import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class RlsDataSource extends DelegatingDataSource {
    public RlsDataSource(DataSource targetDataSource) {
        super(targetDataSource);
    }

    @Override
    public Connection getConnection() throws SQLException {
        Connection c = super.getConnection();
        applyRlsGucIfNeeded(c);
        return c;
    }

    private void applyRlsGucIfNeeded(Connection c) {
        var userId = TenantContext.get();
        if (userId == null) return;

        // só aplica em transação ativa para não "vazar" pro pool
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                && !TransactionSynchronizationManager.isSynchronizationActive()) return;

        try (PreparedStatement ps = c.prepareStatement("select set_config('app.user_id', ?, true)")) {
            ps.setString(1, userId.toString());
            ps.execute();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to set RLS GUC app.user_id", e);
        }
    }
}