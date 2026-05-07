package com.yy.agentlab.web.dto;

import com.yy.agentlab.domain.document.DocumentChunk;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record DocumentChunkResponse(
        UUID id,
        UUID documentId,
        int chunkIndex,
        String content,
        int tokenCount,
        Map<String, Object> metadata,
        Instant createdAt
) {
    public static DocumentChunkResponse from(DocumentChunk chunk) {
        return new DocumentChunkResponse(
                chunk.id(),
                chunk.documentId(),
                chunk.chunkIndex(),
                chunk.content(),
                chunk.tokenCount(),
                chunk.metadata(),
                chunk.createdAt()
        );
    }
}
