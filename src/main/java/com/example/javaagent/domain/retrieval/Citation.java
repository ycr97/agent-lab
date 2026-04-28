package com.example.javaagent.domain.retrieval;

import java.util.Objects;
import java.util.UUID;

public record Citation(UUID documentId, String filename, UUID chunkId, String snippet, double score) {
    public Citation {
        Objects.requireNonNull(documentId, "documentId");
        requireNonBlank(filename, "filename");
        Objects.requireNonNull(chunkId, "chunkId");
        Objects.requireNonNull(snippet, "snippet");
    }

    private static void requireNonBlank(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
