package com.example.javaagent.domain.retrieval;

import java.util.UUID;

public record RetrievalResult(UUID documentId, String filename, UUID chunkId, String content, double score) {
}
