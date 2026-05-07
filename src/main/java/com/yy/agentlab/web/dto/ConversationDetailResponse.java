package com.yy.agentlab.web.dto;

import com.yy.agentlab.domain.conversation.Conversation;
import com.yy.agentlab.domain.conversation.ConversationMessage;

import java.util.List;

public record ConversationDetailResponse(ConversationResponse conversation, List<MessageResponse> messages) {
    public static ConversationDetailResponse from(Conversation conversation, List<ConversationMessage> messages) {
        return new ConversationDetailResponse(
                ConversationResponse.from(conversation),
                messages.stream().map(MessageResponse::from).toList()
        );
    }
}
