package com.yy.agentlab.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.Disposable;

import java.io.IOException;
import java.util.Map;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

class ChatSseStreamSessionTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void disposesUpstreamWhenTokenSendFails() {
        TestEmitter emitter = new TestEmitter(2);
        ChatSseStreamSession session = new ChatSseStreamSession(emitter, objectMapper);
        TestDisposable upstream = new TestDisposable();

        assertThat(session.sendEvent("retrieval_started", Map.of("status", "started"))).isTrue();
        session.bind(upstream);

        session.sendEvent("token", Map.of("content", "hello"));

        assertThat(upstream.disposed).isTrue();
        assertThat(emitter.completeError).isInstanceOf(IOException.class);
        assertThat(emitter.sendCount).isEqualTo(2);

        session.completeStream();

        assertThat(emitter.sendCount).isEqualTo(2);
        assertThat(emitter.completeCount).isZero();
    }

    @Test
    void timeoutDisposesUpstreamAndIgnoresLateTokens() {
        TestEmitter emitter = new TestEmitter();
        ChatSseStreamSession session = new ChatSseStreamSession(emitter, objectMapper);
        TestDisposable upstream = new TestDisposable();

        assertThat(session.sendEvent("retrieval_started", Map.of("status", "started"))).isTrue();
        session.bind(upstream);

        emitter.triggerTimeout();
        session.sendEvent("token", Map.of("content", "late"));

        assertThat(upstream.disposed).isTrue();
        assertThat(emitter.sendCount).isEqualTo(1);
    }

    @Test
    void upstreamErrorSendsErrorEventThenCompletesWithOriginalError() {
        TestEmitter emitter = new TestEmitter();
        ChatSseStreamSession session = new ChatSseStreamSession(emitter, objectMapper);
        TestDisposable upstream = new TestDisposable();
        RuntimeException error = new RuntimeException("model failed");

        assertThat(session.sendEvent("retrieval_started", Map.of("status", "started"))).isTrue();
        session.bind(upstream);

        session.completeWithStreamError(error);

        assertThat(upstream.disposed).isTrue();
        assertThat(emitter.sendCount).isEqualTo(2);
        assertThat(emitter.completeError).isSameAs(error);

        session.completeStream();

        assertThat(emitter.sendCount).isEqualTo(2);
        assertThat(emitter.completeCount).isZero();
    }

    private static final class TestDisposable implements Disposable {

        private boolean disposed;

        @Override
        public void dispose() {
            disposed = true;
        }

        @Override
        public boolean isDisposed() {
            return disposed;
        }
    }

    private static final class TestEmitter extends SseEmitter {

        private final int failingSendNumber;
        private int sendCount;
        private int completeCount;
        private Throwable completeError;
        private Runnable timeoutCallback;
        private Runnable completionCallback;
        private Consumer<Throwable> errorCallback;

        private TestEmitter() {
            this(-1);
        }

        private TestEmitter(int failingSendNumber) {
            this.failingSendNumber = failingSendNumber;
        }

        @Override
        public void send(SseEventBuilder builder) throws IOException {
            sendCount++;
            if (sendCount == failingSendNumber) {
                throw new IOException("send failed");
            }
        }

        @Override
        public void complete() {
            completeCount++;
            if (completionCallback != null) {
                completionCallback.run();
            }
        }

        @Override
        public void completeWithError(Throwable ex) {
            completeError = ex;
            if (errorCallback != null) {
                errorCallback.accept(ex);
            }
        }

        @Override
        public void onTimeout(Runnable callback) {
            timeoutCallback = callback;
        }

        @Override
        public void onCompletion(Runnable callback) {
            completionCallback = callback;
        }

        @Override
        public void onError(Consumer<Throwable> callback) {
            errorCallback = callback;
        }

        private void triggerTimeout() {
            timeoutCallback.run();
        }
    }
}
