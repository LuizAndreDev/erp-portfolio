package com.luizandre.erp.importjob;

import com.luizandre.erp.tenant.TenantContext;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ImportJobService {

    public record AccountRow(UUID id, String name) {}

    public record ImportJobRow(
            UUID id,
            UUID accountId,
            String status,
            int attempts,
            OffsetDateTime createdAt,
            OffsetDateTime heartbeatAt,
            String errorMessage,
            String storedPath,
            String checksumSha256
    ) {}

    private final JdbcTemplate tenantJdbc;
    private final Path storageDir;

    public ImportJobService(
            @Qualifier("tenantJdbc") JdbcTemplate tenantJdbc,
            @Value("${app.imports.storage-dir:./data/imports}") String storageDir
    ) {
        this.tenantJdbc = tenantJdbc;
        this.storageDir = Paths.get(storageDir);
    }

    @Transactional(transactionManager = "tenantTx", readOnly = true)
    public List<AccountRow> listAccounts() {
        return tenantJdbc.query(
                "select id, name from accounts order by created_at",
                (rs, i) -> new AccountRow(
                        UUID.fromString(rs.getString("id")),
                        rs.getString("name")
                )
        );
    }

    @Transactional(transactionManager = "tenantTx")
    public UUID createJob(UUID accountId, MultipartFile file) {
        UUID userId = TenantContext.get();
        if (userId == null) throw new IllegalStateException("TenantContext userId está nulo.");
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Arquivo CSV vazio.");

        // garante que a account existe (RLS garante que é do usuário)
        Integer exists = tenantJdbc.queryForObject(
                "select count(*) from accounts where id = ?",
                Integer.class,
                accountId
        );
        if (exists == null || exists == 0) {
            throw new IllegalArgumentException("Conta inválida (ou não pertence ao usuário).");
        }

        UUID jobId = UUID.randomUUID();

        try {
            Files.createDirectories(storageDir);

            Path target = storageDir.resolve(jobId + ".csv");
            MessageDigest md = MessageDigest.getInstance("SHA-256");

            try (InputStream in = file.getInputStream();
                 OutputStream out = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW)) {

                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) >= 0) {
                    md.update(buf, 0, n);
                    out.write(buf, 0, n);
                }
            }

            String sha256 = HexFormat.of().formatHex(md.digest());
            String storedPath = target.toAbsolutePath().toUri().toString();

            tenantJdbc.update(
                    """
                    insert into import_job (id, user_id, account_id, stored_path, checksum_sha256, status)
                    values (?, ?, ?, ?, ?, 'PENDING')
                    """,
                    jobId, userId, accountId, storedPath, sha256
            );

            return jobId;

        } catch (Exception e) {
            // best-effort cleanup do arquivo se falhar o insert
            try { Files.deleteIfExists(storageDir.resolve(jobId + ".csv")); } catch (Exception ignored) {}
            throw new RuntimeException("Falha ao criar import_job: " + e.getMessage(), e);
        }
    }

    @Transactional(transactionManager = "tenantTx", readOnly = true)
    public Optional<ImportJobRow> findJob(UUID id) {
        try {
            ImportJobRow row = tenantJdbc.queryForObject(
                    """
                    select id, account_id, status, attempts, created_at, heartbeat_at, error_message, stored_path, checksum_sha256
                    from import_job
                    where id = ?
                    """,
                    (rs, i) -> new ImportJobRow(
                            UUID.fromString(rs.getString("id")),
                            UUID.fromString(rs.getString("account_id")),
                            rs.getString("status"),
                            rs.getInt("attempts"),
                            rs.getObject("created_at", OffsetDateTime.class),
                            rs.getObject("heartbeat_at", OffsetDateTime.class),
                            rs.getString("error_message"),
                            rs.getString("stored_path"),
                            rs.getString("checksum_sha256")
                    ),
                    id
            );
            return Optional.ofNullable(row);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }
}