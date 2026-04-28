package com.example.javaagent.domain.document;

import java.nio.file.Path;
import java.util.Objects;

public record StoredFile(String originalFilename, String contentType, long size, Path path) {
    public StoredFile {
        requireNonBlank(originalFilename, "originalFilename");
        requireNonBlank(contentType, "contentType");
        if (size < 0) {
            throw new IllegalArgumentException("size must be greater than or equal to 0");
        }
        Objects.requireNonNull(path, "path");
    }

    private static void requireNonBlank(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
