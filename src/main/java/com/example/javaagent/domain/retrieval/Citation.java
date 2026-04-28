package com.example.javaagent.domain.retrieval;

import java.util.UUID;

public record Citation(UUID documentId, String filename, UUID chunkId, String snippet, double score) {
}
