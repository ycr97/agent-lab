package com.example.javaagent.infrastructure.ai;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.StreamingChatModel;
import reactor.core.publisher.Flux;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SpringAiChatPortTest {

    @Mock
    ChatModel chatModel;

    @Mock
    StreamingChatModel streamingChatModel;

    @Test
    void keepsWhitespaceChunksWhenStreaming() {
        SpringAiChatPort chatPort = new SpringAiChatPort(chatModel, streamingChatModel);
        when(streamingChatModel.stream("prompt")).thenReturn(Flux.just("Hello", " ", "world", "\n"));

        assertThat(chatPort.stream("prompt").collectList().block())
                .isEqualTo(List.of("Hello", " ", "world", "\n"));
    }
}
