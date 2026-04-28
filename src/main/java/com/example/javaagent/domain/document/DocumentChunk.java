package com.example.javaagent.domain.document;

import java.time.Instant;
import java.util.Map;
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
}
