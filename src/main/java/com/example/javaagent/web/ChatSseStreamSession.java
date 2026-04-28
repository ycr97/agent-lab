package com.example.javaagent.web;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.Disposable;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

final class ChatSseStreamSession {

    private final SseEmitter emitter;
    private final AtomicBoolean terminated = new AtomicBoolean(false);
    private final AtomicReference<Disposable> upstream = new AtomicReference<>();

    ChatSseStreamSession(SseEmitter emitter) {
        this.emitter = Objects.requireNonNull(emitter, "emitter");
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

    boolean sendRetrievalStarted() {
        return sendEvent("retrieval_started", "started");
    }

    void sendToken(String token) {
        sendEvent("token", token);
    }

    void completeWithStreamError(Throwable error) {
        if (!terminated.compareAndSet(false, true)) {
            return;
        }
        disposeUpstream();

        try {
            // 上游失败时先通知前端，再用原始异常结束响应，保留服务端错误语义。
            emitter.send(SseEmitter.event().name("error").data(errorMessage(error)));
            emitter.completeWithError(error);
        } catch (IOException | IllegalStateException exception) {
            // emitter 已关闭或错误事件写入失败时，使用发送异常结束并避免重复写入。
            emitter.completeWithError(exception);
        }
    }

    void completeStream() {
        if (!terminated.compareAndSet(false, true)) {
            return;
        }
        disposeUpstream();

        try {
            // token 流正常结束后发送完成事件，前端据此收尾而不是猜测连接关闭含义。
            emitter.send(SseEmitter.event().name("message_completed").data("completed"));
            emitter.complete();
        } catch (IOException | IllegalStateException exception) {
            emitter.completeWithError(exception);
        }
    }

    private boolean sendEvent(String name, String data) {
        if (terminated.get()) {
            return false;
        }

        try {
            emitter.send(SseEmitter.event().name(name).data(data));
            return true;
        } catch (IOException | IllegalStateException exception) {
            // 任意 SSE 写失败都视为连接不可用，立即取消上游并关闭 emitter。
            terminateWithSendFailure(exception);
            return false;
        }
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
