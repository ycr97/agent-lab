package com.example.javaagent.infrastructure.ai;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.StreamingChatModel;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.Objects;

@Component
public class SpringAiChatPort implements ChatPort {

    private final ChatModel chatModel;
    private final StreamingChatModel streamingChatModel;

    public SpringAiChatPort(ChatModel chatModel, StreamingChatModel streamingChatModel) {
        this.chatModel = chatModel;
        this.streamingChatModel = streamingChatModel;
    }

    @Override
    public String chat(String prompt) {
        requireText(prompt, "prompt");
        return Objects.toString(chatModel.call(prompt), "");
    }

    @Override
    public Flux<String> stream(String prompt) {
        requireText(prompt, "prompt");
        // 流式模型可能发出心跳或仅包含空白的增量；端口只向上游暴露可拼接的文本片段。
        return streamingChatModel.stream(prompt)
                .filter(chunk -> chunk != null && !chunk.isBlank());
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
