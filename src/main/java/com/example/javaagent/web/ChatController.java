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

import java.io.IOException;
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

        try {
            // 先通知前端检索流程已启动，便于 UI 进入流式回答的加载状态。
            emitter.send(SseEmitter.event().name("retrieval_started").data("started"));
        } catch (IOException exception) {
            // 客户端在首个事件前断开时，立即以错误结束，避免继续订阅上游流。
            emitter.completeWithError(exception);
            return emitter;
        }

        chatService.streamAnswer(conversationId, request.message())
                .subscribe(
                        token -> sendEvent(emitter, "token", token),
                        error -> completeWithStreamError(emitter, error),
                        () -> completeStream(emitter)
                );

        return emitter;
    }

    private static void sendEvent(SseEmitter emitter, String name, String data) {
        try {
            emitter.send(SseEmitter.event().name(name).data(data));
        } catch (IOException exception) {
            // SSE 写入失败通常表示客户端已断开，交给 Spring 关闭响应资源。
            emitter.completeWithError(exception);
        }
    }

    private static void completeWithStreamError(SseEmitter emitter, Throwable error) {
        try {
            // 先把错误事件推给前端，再用上游异常结束响应，保留服务端错误语义。
            emitter.send(SseEmitter.event().name("error").data(error.getMessage()));
            emitter.completeWithError(error);
        } catch (IOException exception) {
            // 如果错误事件本身发送失败，保留发送异常作为响应结束原因。
            emitter.completeWithError(exception);
        }
    }

    private static void completeStream(SseEmitter emitter) {
        try {
            // token 流正常结束后发送完成事件，前端据此收尾而不是猜测连接关闭含义。
            emitter.send(SseEmitter.event().name("message_completed").data("completed"));
            emitter.complete();
        } catch (IOException exception) {
            emitter.completeWithError(exception);
        }
    }
}
