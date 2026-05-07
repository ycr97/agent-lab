package com.yy.agentlab.application;

import com.yy.agentlab.domain.retrieval.Citation;

import java.util.List;
import java.util.UUID;

public sealed interface ChatStreamEvent permits
        ChatStreamEvent.RetrievalStarted,
        ChatStreamEvent.RetrievalCompleted,
        ChatStreamEvent.Token,
        ChatStreamEvent.Completed {

    String eventName();

    record RetrievalStarted() implements ChatStreamEvent {
        @Override
        public String eventName() {
            return "retrieval_started";
        }
    }

    record RetrievalCompleted(List<Citation> citations) implements ChatStreamEvent {
        public RetrievalCompleted {
            citations = citations == null ? List.of() : List.copyOf(citations);
        }

        @Override
        public String eventName() {
            return "retrieval_completed";
        }
    }

    record Token(String content) implements ChatStreamEvent {
        @Override
        public String eventName() {
            return "token";
        }
    }

    record Completed(UUID messageId, List<Citation> citations) implements ChatStreamEvent {
        public Completed {
            citations = citations == null ? List.of() : List.copyOf(citations);
        }

        @Override
        public String eventName() {
            return "completed";
        }
    }
}
