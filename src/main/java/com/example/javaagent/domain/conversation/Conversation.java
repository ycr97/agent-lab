package com.example.javaagent.domain.conversation;

import java.time.Instant;
import java.util.UUID;

public record Conversation(UUID id, String title, Instant createdAt, Instant updatedAt) {
}
