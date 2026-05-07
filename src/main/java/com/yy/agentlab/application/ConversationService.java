package com.yy.agentlab.application;

import com.yy.agentlab.domain.conversation.Conversation;
import com.yy.agentlab.domain.conversation.ConversationMessage;
import com.yy.agentlab.infrastructure.persistence.JdbcConversationRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class ConversationService {

    private final JdbcConversationRepository repository;

    public ConversationService(JdbcConversationRepository repository) {
        this.repository = repository;
    }

    public Conversation createConversation() {
        return repository.create("New conversation");
    }

    public List<Conversation> listConversations() {
        return repository.findAll();
    }

    public Conversation getConversation(UUID conversationId) {
        return repository.findById(conversationId)
                .orElseThrow(() -> new IllegalArgumentException("Conversation not found: " + conversationId));
    }

    public List<ConversationMessage> listMessages(UUID conversationId) {
        getConversation(conversationId);
        return repository.findMessages(conversationId);
    }

    public void deleteConversation(UUID conversationId) {
        if (!repository.deleteById(conversationId)) {
            throw new IllegalArgumentException("Conversation not found: " + conversationId);
        }
    }
}
