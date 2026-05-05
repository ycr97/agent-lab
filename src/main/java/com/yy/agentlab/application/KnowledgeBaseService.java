package com.yy.agentlab.application;

import com.yy.agentlab.domain.document.DocumentChunk;
import com.yy.agentlab.domain.document.KnowledgeDocument;
import com.yy.agentlab.infrastructure.persistence.JdbcDocumentRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class KnowledgeBaseService {

    private final JdbcDocumentRepository repository;

    public KnowledgeBaseService(JdbcDocumentRepository repository) {
        this.repository = repository;
    }

    public List<KnowledgeDocument> listDocuments() {
        return repository.findAll();
    }

    public DocumentDetail getDocument(UUID documentId) {
        KnowledgeDocument document = repository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found: " + documentId));
        return new DocumentDetail(document, repository.findChunksByDocumentId(documentId));
    }

    public void deleteDocument(UUID documentId) {
        if (!repository.deleteById(documentId)) {
            throw new IllegalArgumentException("Document not found: " + documentId);
        }
    }

    public record DocumentDetail(KnowledgeDocument document, List<DocumentChunk> chunks) {
        public DocumentDetail {
            Objects.requireNonNull(document, "document");
            chunks = List.copyOf(Objects.requireNonNull(chunks, "chunks"));
        }
    }
}
