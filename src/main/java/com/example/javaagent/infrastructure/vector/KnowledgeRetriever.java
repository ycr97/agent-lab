package com.example.javaagent.infrastructure.vector;

import com.example.javaagent.domain.retrieval.RetrievalResult;

import java.util.List;

public interface KnowledgeRetriever {
    List<RetrievalResult> retrieve(String query, int topK);
}
