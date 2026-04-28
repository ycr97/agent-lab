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
        // 空格和换行是模型输出的一部分，只剔除异常的 null chunk，避免破坏文本拼接边界。
        return streamingChatModel.stream(prompt)
                .filter(Objects::nonNull);
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
