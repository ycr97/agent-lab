package com.yy.agentlab.web;

import com.yy.agentlab.application.ChatService;
import com.yy.agentlab.application.ConversationService;
import com.yy.agentlab.domain.conversation.Conversation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ChatController.class)
class ChatControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ConversationService conversationService;

    @MockitoBean
    ChatService chatService;

    @Test
    void listsConversations() throws Exception {
        Conversation conversation = conversation();
        when(conversationService.listConversations()).thenReturn(List.of(conversation));

        mockMvc.perform(get("/api/conversations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(conversation.id().toString()))
                .andExpect(jsonPath("$[0].title").value("New conversation"));
    }

    @Test
    void returnsConversationDetail() throws Exception {
        Conversation conversation = conversation();
        when(conversationService.getConversation(conversation.id())).thenReturn(conversation);
        when(conversationService.listMessages(conversation.id())).thenReturn(List.of());

        mockMvc.perform(get("/api/conversations/{conversationId}", conversation.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversation.id").value(conversation.id().toString()))
                .andExpect(jsonPath("$.messages").isArray());
    }

    @Test
    void deletesConversation() throws Exception {
        UUID conversationId = UUID.randomUUID();

        mockMvc.perform(delete("/api/conversations/{conversationId}", conversationId))
                .andExpect(status().isNoContent());

        verify(conversationService).deleteConversation(conversationId);
    }

    private static Conversation conversation() {
        return new Conversation(
                UUID.randomUUID(),
                "New conversation",
                Instant.parse("2026-05-05T00:00:00Z"),
                Instant.parse("2026-05-05T00:00:00Z")
        );
    }
}
