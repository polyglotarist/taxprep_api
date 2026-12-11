package com.taxprep.api.integration;

import com.taxprep.api.TestcontainersConfiguration;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.storage.DatabaseFileStorage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.unit.DataSize;

import java.io.ByteArrayInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Files kept in PostgreSQL, and the cap on their total size. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class DatabaseFileStorageIT {

    @Autowired JdbcTemplate jdbc;

    @Test
    void storesLoadsAndDeletes() throws Exception {
        DatabaseFileStorage storage = new DatabaseFileStorage(jdbc, DataSize.ofKilobytes(1));
        String key = storage.store(new ByteArrayInputStream("hello".getBytes()));
        assertThat(storage.load(key).getContentAsByteArray()).isEqualTo("hello".getBytes());
        storage.delete(key);
        assertThatThrownBy(() -> storage.load(key)).hasMessageContaining("missing");
    }

    @Test
    void refusesUploadsOnceTheTotalCapIsReached() throws Exception {
        DatabaseFileStorage storage = new DatabaseFileStorage(jdbc, DataSize.ofBytes(10));
        storage.store(new ByteArrayInputStream(new byte[8]));
        assertThatThrownBy(() -> storage.store(new ByteArrayInputStream(new byte[3])))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("storage is full");
    }
}
