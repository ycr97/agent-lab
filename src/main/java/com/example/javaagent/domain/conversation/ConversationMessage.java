package com.example.javaagent.domain.conversation;

import com.example.javaagent.domain.retrieval.Citation;

import java.time.Instant;
import java.util.List;
import java.util.Map;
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
}
