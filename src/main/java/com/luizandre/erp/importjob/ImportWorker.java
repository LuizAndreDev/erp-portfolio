package com.luizandre.erp.importjob;

import com.luizandre.erp.tenant.TenantContext;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.*;

@Service
@ConditionalOnProperty(value = "worker.enabled", havingValue = "true")
public class ImportWorker {

    private final JdbcTemplate queueJdbc;
    private final JdbcTemplate tenantJdbc;
    private final TransactionTemplate queueTx;
    private final TransactionTemplate tenantTx;
    private final String workerId = UUID.randomUUID().toString();

    public ImportWorker(
            @Qualifier("queueJdbc") JdbcTemplate queueJdbc,
            @Qualifier("tenantJdbc") JdbcTemplate tenantJdbc,
            @Qualifier("queueTx") org.springframework.jdbc.datasource.DataSourceTransactionManager queueTxManager,
            @Qualifier("tenantTx") org.springframework.jdbc.datasource.DataSourceTransactionManager tenantTxManager
    ) {
        this.queueJdbc = queueJdbc;
        this.tenantJdbc = tenantJdbc;
        this.queueTx = new TransactionTemplate(queueTxManager);
        this.tenantTx = new TransactionTemplate(tenantTxManager);
    }

    record Job(UUID id, UUID userId) {}

    @Scheduled(fixedDelayString = "${worker.pollDelayMs:1500}")
    public void poll() {
        Optional<Job> job = queueTx.execute(s -> claimNextJob());
        if (job == null || job.isEmpty()) return;

        try {
            // Processamento mínimo: só registra heartbeat no tenant DS (valida RLS+SET LOCAL)
            TenantContext.set(job.get().userId);

            tenantTx.execute(s -> {
                tenantJdbc.update("update import_job set heartbeat_at=now() where id=?", job.get().id);
                return null;
            });

            // Finaliza (queue DS)
            queueTx.execute(s -> {
                queueJdbc.update("update import_job set status='COMPLETED', heartbeat_at=now() where id=?", job.get().id);
                return null;
            });

            System.out.println("Job completed: " + job.get().id);

        } catch (Exception e) {
            queueTx.execute(s -> {
                queueJdbc.update("""
          update import_job
          set status='FAILED',
              error_message = left(?, 4000),
              next_run_at = now() + interval '5 minutes',
              heartbeat_at=now(),
              locked_by=null,
              locked_at=null
          where id=?
        """, e.toString(), job.get().id);
                return null;
            });
            System.err.println("Job failed: " + job.get().id + " err=" + e);
        } finally {
            TenantContext.clear();
        }
    }

    private Optional<Job> claimNextJob() {
        List<Job> rows = queueJdbc.query("""
      WITH picked AS (
        SELECT id, user_id
        FROM import_job
        WHERE status IN ('PENDING','FAILED')
          AND next_run_at <= now()
        ORDER BY created_at
        FOR UPDATE SKIP LOCKED
        LIMIT 1
      )
      UPDATE import_job j
      SET status='PROCESSING',
          locked_by=?,
          locked_at=now(),
          heartbeat_at=now(),
          attempts = attempts + 1,
          error_message = null
      FROM picked
      WHERE j.id = picked.id
      RETURNING picked.id, picked.user_id;
    """, (rs, i) -> new Job(
                UUID.fromString(rs.getString("id")),
                UUID.fromString(rs.getString("user_id"))
        ), workerId);

        return rows.stream().findFirst();
    }

    @Scheduled(fixedDelayString = "${worker.reapDelayMs:300000}")
    public void reapZombies() {
        int updated = queueJdbc.update("""
      UPDATE import_job
      SET status='FAILED',
          error_message='Worker timeout (Zombie Job)',
          next_run_at=now(),
          locked_by=null,
          locked_at=null,
          heartbeat_at=now()
      WHERE status='PROCESSING'
        AND heartbeat_at < now() - interval '15 minutes'
    """);

        if (updated > 0) {
            System.out.println("Reaped zombie jobs: " + updated);
        }
    }
}