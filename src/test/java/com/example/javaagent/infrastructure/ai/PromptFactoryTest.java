package com.example.javaagent.infrastructure.ai;

import com.example.javaagent.domain.conversation.ConversationMessage;
import com.example.javaagent.domain.conversation.MessageRole;
import com.example.javaagent.domain.retrieval.RetrievalResult;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PromptFactoryTest {

    private final PromptFactory promptFactory = new PromptFactory();

    @Test
    void buildsPromptWithHistoryRetrievalContextAndQuestion() {
        UUID conversationId = UUID.randomUUID();
        ConversationMessage history = new ConversationMessage(
                UUID.randomUUID(),
                conversationId,
                MessageRole.USER,
                "我想了解项目部署方式",
                List.of(),
                Map.of(),
                Instant.parse("2026-04-28T00:00:00Z")
        );
        RetrievalResult retrievalResult = new RetrievalResult(
                UUID.randomUUID(),
                "部署手册.md",
                UUID.randomUUID(),
                "生产环境使用 Docker Compose 启动，并通过 Nginx 反向代理。",
                0.91
        );

        String prompt = promptFactory.buildAnswerPrompt(
                List.of(history),
                List.of(retrievalResult),
                "生产环境怎么部署？"
        );

        assertThat(prompt)
                .contains("个人知识库助手")
                .contains("只能基于下面给定的知识库片段回答用户问题")
                .contains("## 最近对话")
                .contains("USER: 我想了解项目部署方式")
                .contains("## 知识库片段")
                .contains("[1] filename=部署手册.md, score=0.91")
                .contains("生产环境使用 Docker Compose 启动")
                .contains("## 用户问题")
                .contains("生产环境怎么部署？");
    }

    @Test
    void buildsPromptWithEmptySectionsWhenHistoryAndRetrievalAreNull() {
        String prompt = promptFactory.buildAnswerPrompt(null, null, "有什么资料？");

        assertThat(prompt)
                .contains("## 最近对话\n（无）")
                .contains("## 知识库片段\n（无）")
                .contains("## 用户问题\n有什么资料？");
    }

    @Test
    void rejectsBlankQuestion() {
        assertThatThrownBy(() -> promptFactory.buildAnswerPrompt(List.of(), List.of(), "  \n "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("question must not be blank");
    }
}
