package com.example.javaagent.domain.document;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record DocumentChunk(
        UUID id,
        UUID documentId,
        int chunkIndex,
        String content,
        int tokenCount,
        Map<String, Object> metadata,
        Instant createdAt
) {
    public DocumentChunk {
        requireNonBlank(content, "content");
        if (chunkIndex < 0) {
            throw new IllegalArgumentException("chunkIndex must be greater than or equal to 0");
        }
        if (tokenCount < 0) {
            throw new IllegalArgumentException("tokenCount must be greater than or equal to 0");
        }
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(documentId, "documentId");
        Objects.requireNonNull(createdAt, "createdAt");
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    private static void requireNonBlank(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
