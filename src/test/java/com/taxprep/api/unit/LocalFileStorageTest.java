package com.taxprep.api.unit;

import com.taxprep.api.storage.LocalFileStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalFileStorageTest {

    @TempDir Path dir;

    @Test
    void storeLoadAndDelete() throws Exception {
        LocalFileStorage storage = new LocalFileStorage(dir);

        String key = storage.store(new ByteArrayInputStream("%PDF-1.4 hello".getBytes()));

        assertThat(key).matches("[0-9a-f-]{36}");
        assertThat(storage.load(key).getContentAsByteArray()).isEqualTo("%PDF-1.4 hello".getBytes());
        storage.delete(key);
        assertThat(Files.list(dir)).isEmpty();
        assertThatThrownBy(() -> storage.load(key)).isInstanceOf(UncheckedIOException.class);
    }

    @Test
    void rejectsKeysThatCouldEscapeTheFolder() throws Exception {
        LocalFileStorage storage = new LocalFileStorage(dir);

        assertThatThrownBy(() -> storage.load("../../etc/passwd")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.load(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
