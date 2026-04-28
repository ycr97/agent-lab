package com.example.javaagent.web;

import com.example.javaagent.application.ChatService;
import com.example.javaagent.application.ChatService.Answer;
import com.example.javaagent.application.ConversationService;
import com.example.javaagent.domain.conversation.Conversation;
import com.example.javaagent.web.dto.ChatRequest;
import com.example.javaagent.web.dto.ChatResponse;
import com.example.javaagent.web.dto.CreateConversationResponse;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.BaseSubscriber;

import java.util.UUID;

@RestController
@RequestMapping("/api/conversations")
public class ChatController {

    private static final long STREAM_TIMEOUT_MS = 180_000L;

    private final ConversationService conversationService;
    private final ChatService chatService;

    public ChatController(ConversationService conversationService, ChatService chatService) {
        this.conversationService = conversationService;
        this.chatService = chatService;
    }

    @PostMapping
    public CreateConversationResponse createConversation() {
        Conversation conversation = conversationService.createConversation();
        return new CreateConversationResponse(conversation.id(), conversation.title());
    }

    @PostMapping("/{conversationId}/messages")
    public ChatResponse answer(@PathVariable UUID conversationId, @Valid @RequestBody ChatRequest request) {
        Answer answer = chatService.answer(conversationId, request.message());
        return new ChatResponse(answer.content(), answer.citations());
    }

    @PostMapping(value = "/{conversationId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable UUID conversationId, @Valid @RequestBody ChatRequest request) {
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        ChatSseStreamSession session = new ChatSseStreamSession(emitter);

        // 首个事件发送失败时不订阅模型流，避免客户端已断开仍产生上游调用成本。
        if (!session.sendRetrievalStarted()) {
            return emitter;
        }

        chatService.streamAnswer(conversationId, request.message())
                .subscribe(new BaseSubscriber<>() {
                    @Override
                    protected void hookOnSubscribe(org.reactivestreams.Subscription subscription) {
                        // 订阅建立后立即托管给 SSE 会话，timeout/断连/send 失败都能反向取消上游。
                        session.bind(this);
                        subscription.request(Long.MAX_VALUE);
                    }

                    @Override
                    protected void hookOnNext(String token) {
                        session.sendToken(token);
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
