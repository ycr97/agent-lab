package com.example.javaagent.domain.document;

import java.time.Instant;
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
}
