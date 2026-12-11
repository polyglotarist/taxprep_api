package com.taxprep.api.storage;

import com.taxprep.api.exception.BusinessRuleException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.UUID;

/**
 * Keeps uploaded files in Postgres (table stored_file). For free hosts whose disk is wiped on every restart,
 * such as the public demo on Render. Files are small there (the demo caps uploads at a few MB), so bytea is fine;
 * real production moves to S3 with the AWS steps.
 */
@Component
@ConditionalOnProperty(name = "app.storage.type", havingValue = "database")
public class DatabaseFileStorage implements FileStorage {

    private final JdbcTemplate jdbc;
    private final long maxTotalBytes;

    public DatabaseFileStorage(JdbcTemplate jdbc,
                               @Value("${app.storage.max-total-size:200MB}") DataSize maxTotal) {
        this.jdbc = jdbc;
        this.maxTotalBytes = maxTotal.toBytes();
    }

    @Override
    public String store(InputStream content) throws IOException {
        byte[] bytes = content.readAllBytes();
        Long used = jdbc.queryForObject("SELECT COALESCE(SUM(size_bytes), 0) FROM stored_file", Long.class);
        if (used != null && used + bytes.length > maxTotalBytes) {
            throw new BusinessRuleException("The demo's file storage is full. It is emptied at the next daily reset.");
        }
        String key = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO stored_file (storage_key, content, size_bytes) VALUES (?, ?, ?)",
            key, bytes, (long) bytes.length);
        return key;
    }

    @Override
    public Resource load(String key) {
        List<byte[]> rows = jdbc.query("SELECT content FROM stored_file WHERE storage_key = ?",
            (rs, i) -> rs.getBytes(1), key);
        if (rows.isEmpty()) {
            throw new UncheckedIOException(new IOException("Stored file " + key + " is missing"));
        }
        return new ByteArrayResource(rows.getFirst());
    }

    @Override
    public void delete(String key) {
        jdbc.update("DELETE FROM stored_file WHERE storage_key = ?", key);
    }
}
