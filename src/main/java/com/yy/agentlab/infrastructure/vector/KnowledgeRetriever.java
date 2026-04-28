package com.yy.agentlab.infrastructure.vector;

import com.yy.agentlab.domain.retrieval.RetrievalResult;

import java.util.List;

public interface KnowledgeRetriever {
    List<RetrievalResult> retrieve(String query, int topK);
}
