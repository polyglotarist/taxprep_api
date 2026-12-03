package com.taxprep.api.unit;

import com.taxprep.api.storage.FileTypeDetector;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FileTypeDetectorTest {

    @Test
    void recognisesPdfPngAndJpeg() {
        assertThat(FileTypeDetector.detect("%PDF-1.7".getBytes())).contains("application/pdf");
        assertThat(FileTypeDetector.detect(new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'})).contains("image/png");
        assertThat(FileTypeDetector.detect(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0})).contains("image/jpeg");
    }

    @Test
    void rejectsEverythingElse() {
        assertThat(FileTypeDetector.detect("MZ\u0090\u0000".getBytes())).isEmpty();   // Windows .exe
        assertThat(FileTypeDetector.detect("<html>".getBytes())).isEmpty();
        assertThat(FileTypeDetector.detect(new byte[]{'%', 'P'})).isEmpty();          // too short
        assertThat(FileTypeDetector.detect(new byte[0])).isEmpty();
    }
}
