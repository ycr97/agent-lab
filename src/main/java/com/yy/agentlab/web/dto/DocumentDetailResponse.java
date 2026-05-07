package com.yy.agentlab.web.dto;

import com.yy.agentlab.application.KnowledgeBaseService;

import java.util.List;

public record DocumentDetailResponse(DocumentResponse document, List<DocumentChunkResponse> chunks) {
    public static DocumentDetailResponse from(KnowledgeBaseService.DocumentDetail detail) {
        return new DocumentDetailResponse(
                DocumentResponse.from(detail.document()),
                detail.chunks().stream().map(DocumentChunkResponse::from).toList()
        );
    }
}
