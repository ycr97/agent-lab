package com.example.javaagent.domain.conversation;

import com.example.javaagent.domain.retrieval.Citation;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record ConversationMessage(
        UUID id,
        UUID conversationId,
        MessageRole role,
        String content,
        List<Citation> citations,
        Map<String, Object> tokenUsage,
        Instant createdAt
) {
    public ConversationMessage {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(conversationId, "conversationId");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(createdAt, "createdAt");
        citations = citations == null ? List.of() : List.copyOf(citations);
        tokenUsage = tokenUsage == null ? Map.of() : Map.copyOf(tokenUsage);
    }
}
