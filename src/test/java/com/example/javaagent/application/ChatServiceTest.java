package com.example.javaagent.application;

import com.example.javaagent.config.AppProperties;
import com.example.javaagent.domain.conversation.ConversationMessage;
import com.example.javaagent.domain.conversation.MessageRole;
import com.example.javaagent.domain.retrieval.Citation;
import com.example.javaagent.domain.retrieval.RetrievalResult;
import com.example.javaagent.infrastructure.ai.ChatPort;
import com.example.javaagent.infrastructure.ai.PromptFactory;
import com.example.javaagent.infrastructure.persistence.JdbcConversationRepository;
import com.example.javaagent.infrastructure.vector.KnowledgeRetriever;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock
    JdbcConversationRepository repository;

    @Mock
    KnowledgeRetriever knowledgeRetriever;

    @Mock
    PromptFactory promptFactory;

    @Mock
    ChatPort chatPort;

    private ChatService chatService;
    private UUID conversationId;
    private ConversationMessage oldHistory;
    private RetrievalResult retrievalResult;
    private SimpleMeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties(
                new AppProperties.Storage("/tmp/java-agent-test"),
                new AppProperties.Rag(200, 0, 3, 2, 1024)
        );
        meterRegistry = new SimpleMeterRegistry();
        chatService = new ChatService(repository, knowledgeRetriever, promptFactory, chatPort, properties, meterRegistry);
        conversationId = UUID.randomUUID();
        oldHistory = message(MessageRole.ASSISTANT, "上一轮回答");
        retrievalResult = new RetrievalResult(
                UUID.randomUUID(),
                "知识库.md",
                UUID.randomUUID(),
                "x".repeat(181),
                0.88
        );
    }

    @Test
    void answerUsesPreviousHistoryPersistsUserBeforeAssistantAndReturnsCitations() {
        when(repository.findRecentMessages(conversationId, 2)).thenReturn(List.of(oldHistory));
        when(knowledgeRetriever.retrieve("本轮问题", 3)).thenReturn(List.of(retrievalResult));
        when(promptFactory.buildAnswerPrompt(anyList(), anyList(), eq("本轮问题"))).thenReturn("prompt");
        when(chatPort.chat("prompt")).thenReturn("最终回答");

        ChatService.Answer answer = chatService.answer(conversationId, "本轮问题");

        assertThat(answer.content()).isEqualTo("最终回答");
        assertThat(answer.citations()).hasSize(1);
        Citation citation = answer.citations().getFirst();
        assertThat(citation.filename()).isEqualTo("知识库.md");
        assertThat(citation.snippet()).hasSize(180);
        assertThat(meterRegistry.timer("java_agent.chat.answer").count()).isEqualTo(1);
        assertThat(meterRegistry.counter("java_agent.chat.answer.success").count()).isEqualTo(1.0);

        ArgumentCaptor<List<ConversationMessage>> historyCaptor = ArgumentCaptor.forClass(List.class);
        verify(promptFactory).buildAnswerPrompt(historyCaptor.capture(), eq(List.of(retrievalResult)), eq("本轮问题"));
        assertThat(historyCaptor.getValue()).containsExactly(oldHistory);

        InOrder ordered = inOrder(repository, chatPort);
        ordered.verify(repository).findRecentMessages(conversationId, 2);
        ordered.verify(repository).addMessage(conversationId, MessageRole.USER, "本轮问题", List.of(), Map.of());
        ordered.verify(chatPort).chat("prompt");
        ordered.verify(repository).addMessage(eq(conversationId), eq(MessageRole.ASSISTANT), eq("最终回答"),
                eq(answer.citations()), eq(Map.of()));
    }

    @Test
    void answerRejectsBlankModelResponseWithoutPersistingAssistant() {
        when(repository.findRecentMessages(conversationId, 2)).thenReturn(List.of(oldHistory));
        when(knowledgeRetriever.retrieve("本轮问题", 3)).thenReturn(List.of(retrievalResult));
        when(promptFactory.buildAnswerPrompt(anyList(), anyList(), eq("本轮问题"))).thenReturn("prompt");
        when(chatPort.chat("prompt")).thenReturn("  \n ");

        assertThatThrownBy(() -> chatService.answer(conversationId, "本轮问题"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Chat model returned empty response");

        verify(repository, never()).addMessage(eq(conversationId), eq(MessageRole.ASSISTANT), any(), any(), any());
    }

    @Test
    void streamAnswerPersistsFullAssistantMessageAfterCompleteAndKeepsWhitespace() {
        when(repository.findRecentMessages(conversationId, 2)).thenReturn(List.of(oldHistory));
        when(knowledgeRetriever.retrieve("本轮问题", 3)).thenReturn(List.of(retrievalResult));
        when(promptFactory.buildAnswerPrompt(anyList(), anyList(), eq("本轮问题"))).thenReturn("prompt");
        when(chatPort.stream("prompt")).thenReturn(Flux.just("Hello", " ", "world"));

        assertThat(chatService.streamAnswer(conversationId, "本轮问题").collectList().block())
                .isEqualTo(List.of("Hello", " ", "world"));

        verify(repository).addMessage(eq(conversationId), eq(MessageRole.ASSISTANT), eq("Hello world"),
                anyList(), eq(Map.of()));
    }

    @Test
    void streamAnswerDoesNotPersistAssistantWhenStreamErrors() {
        when(repository.findRecentMessages(conversationId, 2)).thenReturn(List.of(oldHistory));
        when(knowledgeRetriever.retrieve("本轮问题", 3)).thenReturn(List.of(retrievalResult));
        when(promptFactory.buildAnswerPrompt(anyList(), anyList(), eq("本轮问题"))).thenReturn("prompt");
        when(chatPort.stream("prompt")).thenReturn(Flux.concat(
                Flux.just("partial"),
                Flux.error(new IllegalStateException("stream failed"))
        ));

        assertThatThrownBy(() -> chatService.streamAnswer(conversationId, "本轮问题").collectList().block())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("stream failed");

        verify(repository, never()).addMessage(eq(conversationId), eq(MessageRole.ASSISTANT), any(), any(), any());
    }

    @Test
    void streamAnswerRejectsBlankCompletedResponseWithoutPersistingAssistant() {
        when(repository.findRecentMessages(conversationId, 2)).thenReturn(List.of(oldHistory));
        when(knowledgeRetriever.retrieve("本轮问题", 3)).thenReturn(List.of(retrievalResult));
        when(promptFactory.buildAnswerPrompt(anyList(), anyList(), eq("本轮问题"))).thenReturn("prompt");
        when(chatPort.stream("prompt")).thenReturn(Flux.just(" ", "\n"));

        assertThatThrownBy(() -> chatService.streamAnswer(conversationId, "本轮问题").collectList().block())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Chat model returned empty response");

        verify(repository, never()).addMessage(eq(conversationId), eq(MessageRole.ASSISTANT), any(), any(), any());
    }

    @Test
    void streamAnswerKeepsIndependentStateForEachSubscription() {
        when(repository.findRecentMessages(conversationId, 2)).thenReturn(List.of(oldHistory));
        when(knowledgeRetriever.retrieve("本轮问题", 3)).thenReturn(List.of(retrievalResult));
        when(promptFactory.buildAnswerPrompt(anyList(), anyList(), eq("本轮问题"))).thenReturn("prompt");
        when(chatPort.stream("prompt")).thenReturn(Flux.just("A", " ", "B"));

        Flux<String> answer = chatService.streamAnswer(conversationId, "本轮问题");

        assertThat(answer.collectList().block()).isEqualTo(List.of("A", " ", "B"));
        assertThat(answer.collectList().block()).isEqualTo(List.of("A", " ", "B"));

        verify(repository, times(2)).addMessage(eq(conversationId), eq(MessageRole.ASSISTANT), eq("A B"),
                anyList(), eq(Map.of()));
        verify(repository, never()).addMessage(eq(conversationId), eq(MessageRole.ASSISTANT), eq("A BA B"),
                anyList(), anyMap());
    }

    private ConversationMessage message(MessageRole role, String content) {
        return new ConversationMessage(
                UUID.randomUUID(),
                conversationId,
                role,
                content,
                List.of(),
                Map.of(),
                Instant.parse("2026-04-28T00:00:00Z")
        );
    }
}
