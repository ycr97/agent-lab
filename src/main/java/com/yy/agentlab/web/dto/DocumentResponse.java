package com.yy.agentlab.web.dto;

import com.yy.agentlab.domain.document.DocumentStatus;
import com.yy.agentlab.domain.document.KnowledgeDocument;

import java.time.Instant;
import java.util.UUID;

public record DocumentResponse(
        UUID id,
        String filename,
        String contentType,
        long fileSize,
        DocumentStatus status,
        String errorMessage,
        Instant createdAt,
        Instant updatedAt
) {

    public static DocumentResponse from(KnowledgeDocument document) {
        return new DocumentResponse(
                document.id(),
                document.filename(),
                document.contentType(),
                document.fileSize(),
                document.status(),
                document.errorMessage(),
                document.createdAt(),
                document.updatedAt()
        );
    }
}
