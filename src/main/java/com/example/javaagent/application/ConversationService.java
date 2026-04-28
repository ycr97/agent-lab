package com.example.javaagent.application;

import com.example.javaagent.domain.conversation.Conversation;
import com.example.javaagent.infrastructure.persistence.JdbcConversationRepository;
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
