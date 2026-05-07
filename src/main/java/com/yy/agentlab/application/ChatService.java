package com.yy.agentlab.application;

import com.yy.agentlab.config.AppProperties;
import com.yy.agentlab.domain.conversation.ConversationMessage;
import com.yy.agentlab.domain.conversation.MessageRole;
import com.yy.agentlab.domain.retrieval.Citation;
import com.yy.agentlab.domain.retrieval.RetrievalResult;
import com.yy.agentlab.infrastructure.ai.ChatPort;
import com.yy.agentlab.infrastructure.ai.PromptFactory;
import com.yy.agentlab.infrastructure.persistence.JdbcConversationRepository;
import com.yy.agentlab.infrastructure.vector.KnowledgeRetriever;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class ChatService {

    private static final int MAX_SNIPPET_LENGTH = 180;

    private final JdbcConversationRepository repository;
    private final KnowledgeRetriever knowledgeRetriever;
    private final PromptFactory promptFactory;
    private final ChatPort chatPort;
    private final AppProperties properties;
    private final MeterRegistry meterRegistry;

    public ChatService(
            JdbcConversationRepository repository,
            KnowledgeRetriever knowledgeRetriever,
            PromptFactory promptFactory,
            ChatPort chatPort,
            AppProperties properties,
            MeterRegistry meterRegistry
    ) {
        this.repository = repository;
        this.knowledgeRetriever = knowledgeRetriever;
        this.promptFactory = promptFactory;
        this.chatPort = chatPort;
        this.properties = properties;
        this.meterRegistry = meterRegistry;
    }

    public Answer answer(UUID conversationId, String message) {
        validateInput(conversationId, message);

        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            // timer 只包裹已通过输入校验后的同步问答链路，便于观察模型与落库整体耗时。
            PromptContext context = preparePrompt(conversationId, message);
            String content = chatPort.chat(context.prompt());
            requireNonBlankResponse(content);

            repository.addMessage(conversationId, MessageRole.ASSISTANT, content, context.citations(), Map.of());
            // assistant 消息落库后才计为成功回答，避免空响应或落库失败污染成功计数。
            meterRegistry.counter("agent_lab.chat.answer.success").increment();
            return new Answer(content, context.citations());
        } finally {
            sample.stop(meterRegistry.timer("agent_lab.chat.answer"));
        }
    }

    public Flux<String> streamAnswer(UUID conversationId, String message) {
        validateInput(conversationId, message);

        // 每次订阅独立创建 prompt 上下文和缓冲区，避免重复订阅共享 StringBuilder 导致内容累计。
        return Flux.defer(() -> {
            PromptContext context = preparePrompt(conversationId, message);
            StringBuilder answer = new StringBuilder();

            // 只有上游正常完成后才落助手消息，error/cancel 都不会保存半截回答。
            return chatPort.stream(context.prompt())
                    .doOnNext(answer::append)
                    .doOnComplete(() -> {
                        String content = answer.toString();
                        // 流正常结束也可能只有空白 chunk，落库前保持与非流式响应相同的空回答保护。
                        requireNonBlankResponse(content);
                        repository.addMessage(
                                conversationId,
                                MessageRole.ASSISTANT,
                                content,
                                context.citations(),
                                Map.of()
                        );
                    });
        });
    }

    public Flux<ChatStreamEvent> streamAnswerEvents(UUID conversationId, String message) {
        validateInput(conversationId, message);
        return Flux.defer(() -> {
            StringBuilder answer = new StringBuilder();
            PromptContext context = preparePrompt(conversationId, message);
            Flux<ChatStreamEvent> tokens = chatPort.stream(context.prompt())
                    .doOnNext(answer::append)
                    .map(ChatStreamEvent.Token::new);

            return Flux.concat(
                    Flux.just(new ChatStreamEvent.RetrievalStarted(), new ChatStreamEvent.RetrievalCompleted(context.citations())),
                    tokens,
                    Flux.defer(() -> {
                        String content = answer.toString();
                        requireNonBlankResponse(content);
                        ConversationMessage assistant = repository.addMessage(
                                conversationId,
                                MessageRole.ASSISTANT,
                                content,
                                context.citations(),
                                Map.of()
                        );
                        return Flux.just(new ChatStreamEvent.Completed(assistant.id(), context.citations()));
                    })
            );
        });
    }

    private PromptContext preparePrompt(UUID conversationId, String message) {
        List<ConversationMessage> history = loadHistory(conversationId);
        // 先读取上一轮历史，再在调用模型前落库本轮用户消息，避免问题在 history 与 user question 中重复。
        repository.addMessage(conversationId, MessageRole.USER, message, List.of(), Map.of());

        List<RetrievalResult> retrievalResults = knowledgeRetriever.retrieve(message, properties.rag().topK());
        List<Citation> citations = toCitations(retrievalResults);
        String prompt = promptFactory.buildAnswerPrompt(history, retrievalResults, message);
        return new PromptContext(prompt, citations);
    }

    private List<ConversationMessage> loadHistory(UUID conversationId) {
        int historyWindow = properties.rag().historyWindow();
        if (historyWindow <= 0) {
            return List.of();
        }
        return repository.findRecentMessages(conversationId, historyWindow);
    }

    private List<Citation> toCitations(List<RetrievalResult> retrievalResults) {
        // 检索结果转为 citation 时只保留短片段，避免消息 JSON 反复存储完整上下文。
        return retrievalResults.stream()
                .map(result -> new Citation(
                        result.documentId(),
                        result.filename(),
                        result.chunkId(),
                        snippet(result.content()),
                        result.score()
                ))
                .toList();
    }

    private static String snippet(String content) {
        String value = Objects.toString(content, "").trim();
        if (value.isBlank()) {
            return "（片段内容为空）";
        }
        if (value.length() <= MAX_SNIPPET_LENGTH) {
            return value;
        }
        return value.substring(0, MAX_SNIPPET_LENGTH);
    }

    private static void validateInput(UUID conversationId, String message) {
        Objects.requireNonNull(conversationId, "conversationId");
        requireText(message, "message");
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    private static void requireNonBlankResponse(String content) {
        if (content == null || content.isBlank()) {
            throw new IllegalStateException("Chat model returned empty response");
        }
    }

    private record PromptContext(String prompt, List<Citation> citations) {
        private PromptContext {
            citations = List.copyOf(citations);
        }
    }

    public record Answer(String content, List<Citation> citations) {
        public Answer {
            Objects.requireNonNull(content, "content");
            citations = citations == null ? List.of() : List.copyOf(citations);
        }
    }
}
