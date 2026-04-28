package com.example.javaagent.application;

import com.example.javaagent.domain.document.KnowledgeDocument;
import com.example.javaagent.infrastructure.persistence.JdbcDocumentRepository;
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
