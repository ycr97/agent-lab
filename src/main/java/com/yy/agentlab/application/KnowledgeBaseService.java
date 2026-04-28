package com.yy.agentlab.application;

import com.yy.agentlab.domain.document.KnowledgeDocument;
import com.yy.agentlab.infrastructure.persistence.JdbcDocumentRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class KnowledgeBaseService {

    private final JdbcDocumentRepository repository;

    public KnowledgeBaseService(JdbcDocumentRepository repository) {
        this.repository = repository;
    }

    public List<KnowledgeDocument> listDocuments() {
        return repository.findAll();
    }
}
