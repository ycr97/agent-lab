package com.yy.agentlab.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yy.agentlab.application.ChatService;
import com.yy.agentlab.application.ChatService.Answer;
import com.yy.agentlab.application.ChatStreamEvent;
import com.yy.agentlab.application.ConversationService;
import com.yy.agentlab.domain.conversation.Conversation;
import com.yy.agentlab.web.dto.ChatRequest;
import com.yy.agentlab.web.dto.ChatResponse;
import com.yy.agentlab.web.dto.ConversationDetailResponse;
import com.yy.agentlab.web.dto.ConversationResponse;
import com.yy.agentlab.web.dto.CreateConversationResponse;
import com.yy.agentlab.web.dto.MessageResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.BaseSubscriber;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/conversations")
public class ChatController {

    private static final long STREAM_TIMEOUT_MS = 180_000L;

    private final ConversationService conversationService;
    private final ChatService chatService;
    private final ObjectMapper objectMapper;

    public ChatController(ConversationService conversationService, ChatService chatService, ObjectMapper objectMapper) {
        this.conversationService = conversationService;
        this.chatService = chatService;
        this.objectMapper = objectMapper;
    }

    @PostMapping
    public CreateConversationResponse createConversation() {
        Conversation conversation = conversationService.createConversation();
        return new CreateConversationResponse(conversation.id(), conversation.title());
    }

    @GetMapping
    public List<ConversationResponse> listConversations() {
        return conversationService.listConversations().stream()
                .map(ConversationResponse::from)
                .toList();
    }

    @GetMapping("/{conversationId}")
    public ConversationDetailResponse getConversation(@PathVariable UUID conversationId) {
        return ConversationDetailResponse.from(
                conversationService.getConversation(conversationId),
                conversationService.listMessages(conversationId)
        );
    }

    @GetMapping("/{conversationId}/messages")
    public List<MessageResponse> listMessages(@PathVariable UUID conversationId) {
        return conversationService.listMessages(conversationId).stream()
                .map(MessageResponse::from)
                .toList();
    }

    @DeleteMapping("/{conversationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteConversation(@PathVariable UUID conversationId) {
        conversationService.deleteConversation(conversationId);
    }

    @PostMapping("/{conversationId}/messages")
    public ChatResponse answer(@PathVariable UUID conversationId, @Valid @RequestBody ChatRequest request) {
        Answer answer = chatService.answer(conversationId, request.message());
        return new ChatResponse(answer.content(), answer.citations());
    }

    @PostMapping(value = "/{conversationId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable UUID conversationId, @Valid @RequestBody ChatRequest request) {
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        ChatSseStreamSession session = new ChatSseStreamSession(emitter, objectMapper);

        chatService.streamAnswerEvents(conversationId, request.message())
                .subscribe(new BaseSubscriber<>() {
                    @Override
                    protected void hookOnSubscribe(org.reactivestreams.Subscription subscription) {
                        session.bind(this);
                        subscription.request(Long.MAX_VALUE);
                    }

                    @Override
                    protected void hookOnNext(ChatStreamEvent event) {
                        session.sendEvent(event.eventName(), event);
                    }

                    @Override
                    protected void hookOnError(Throwable throwable) {
                        session.completeWithStreamError(throwable);
                    }

                    @Override
                    protected void hookOnComplete() {
                        session.completeStream();
                    }
                });

        return emitter;
    }
}
