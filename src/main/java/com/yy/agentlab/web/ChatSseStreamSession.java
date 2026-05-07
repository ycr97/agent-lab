package com.yy.agentlab.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.Disposable;

import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

final class ChatSseStreamSession {

    private final SseEmitter emitter;
    private final ObjectMapper objectMapper;
    private final AtomicBoolean terminated = new AtomicBoolean(false);
    private final AtomicReference<Disposable> upstream = new AtomicReference<>();

    ChatSseStreamSession(SseEmitter emitter, ObjectMapper objectMapper) {
        this.emitter = Objects.requireNonNull(emitter, "emitter");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
        // Servlet 容器侧的 timeout/完成/断连信号要反向取消 Reactor 流，避免模型继续产出 token。
        this.emitter.onTimeout(this::terminateFromEmitter);
        this.emitter.onCompletion(this::terminateFromEmitter);
        this.emitter.onError(error -> terminateFromEmitter());
    }

    void bind(Disposable disposable) {
        Objects.requireNonNull(disposable, "disposable");
        if (!upstream.compareAndSet(null, disposable)) {
            disposable.dispose();
            return;
        }
        if (terminated.get()) {
            disposable.dispose();
        }
    }

    boolean sendEvent(String name, Object data) {
        if (terminated.get()) {
            return false;
        }
        try {
            emitter.send(SseEmitter.event().name(name).data(objectMapper.writeValueAsString(data)));
            return true;
        } catch (IOException | IllegalStateException exception) {
            terminateWithSendFailure(exception);
            return false;
        }
    }

    void completeWithStreamError(Throwable error) {
        if (!terminated.compareAndSet(false, true)) {
            return;
        }
        disposeUpstream();
        try {
            emitter.send(SseEmitter.event().name("error").data(objectMapper.writeValueAsString(Map.of(
                    "code", "CHAT_STREAM_FAILED",
                    "message", errorMessage(error)
            ))));
            emitter.completeWithError(error);
        } catch (IOException | IllegalStateException exception) {
            emitter.completeWithError(exception);
        }
    }

    void completeStream() {
        if (!terminated.compareAndSet(false, true)) {
            return;
        }
        disposeUpstream();
        emitter.complete();
    }

    private void terminateFromEmitter() {
        if (terminated.compareAndSet(false, true)) {
            disposeUpstream();
        }
    }

    private void terminateWithSendFailure(Throwable error) {
        if (terminated.compareAndSet(false, true)) {
            disposeUpstream();
            emitter.completeWithError(error);
        }
    }

    private void disposeUpstream() {
        Disposable disposable = upstream.getAndSet(null);
        if (disposable != null) {
            disposable.dispose();
        }
    }

    private static String errorMessage(Throwable error) {
        String message = error.getMessage();
        return message == null || message.isBlank() ? error.getClass().getSimpleName() : message;
    }
}
