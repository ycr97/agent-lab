package com.yy.agentlab.web.dto;

import com.yy.agentlab.domain.conversation.ConversationMessage;
import com.yy.agentlab.domain.conversation.MessageRole;
import com.yy.agentlab.domain.retrieval.Citation;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MessageResponse(
        UUID id,
        UUID conversationId,
        MessageRole role,
        String content,
        List<Citation> citations,
        Instant createdAt
) {
    public static MessageResponse from(ConversationMessage message) {
        return new MessageResponse(
                message.id(),
                message.conversationId(),
                message.role(),
                message.content(),
                message.citations(),
                message.createdAt()
        );
    }
}
