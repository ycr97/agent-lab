package com.yy.agentlab.application;

import com.yy.agentlab.domain.conversation.Conversation;
import com.yy.agentlab.infrastructure.persistence.JdbcConversationRepository;
import org.springframework.stereotype.Service;

@Service
public class ConversationService {

    private final JdbcConversationRepository repository;

    public ConversationService(JdbcConversationRepository repository) {
        this.repository = repository;
    }

    public Conversation createConversation() {
        return repository.create("New conversation");
    }
}
