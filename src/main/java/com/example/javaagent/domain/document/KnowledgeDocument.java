package com.example.javaagent.domain.document;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record KnowledgeDocument(
        UUID id,
        String filename,
        String contentType,
        long fileSize,
        String storagePath,
        DocumentStatus status,
        String errorMessage,
        Instant createdAt,
        Instant updatedAt
) {
    public KnowledgeDocument {
        requireNonBlank(filename, "filename");
        requireNonBlank(contentType, "contentType");
        requireNonBlank(storagePath, "storagePath");
        if (fileSize < 0) {
            throw new IllegalArgumentException("fileSize must be greater than or equal to 0");
        }
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
    }

    private static void requireNonBlank(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
