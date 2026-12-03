package com.taxprep.api.storage;

import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.InputStream;

/** Where uploaded files' bytes live. Local disk now; S3 when the app moves to AWS. */
public interface FileStorage {

    /** Stores the bytes and returns a random key; the original file name is never used on disk. */
    String store(InputStream content) throws IOException;

    Resource load(String key);

    void delete(String key);
}
