package com.example.javaagent.infrastructure.ai;

import com.example.javaagent.domain.conversation.ConversationMessage;
import com.example.javaagent.domain.retrieval.RetrievalResult;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class PromptFactory {

    public String buildAnswerPrompt(
            List<ConversationMessage> history,
            List<RetrievalResult> retrievalResults,
            String question
    ) {
        requireText(question, "question");
        List<ConversationMessage> safeHistory = history == null ? List.of() : history;
        List<RetrievalResult> safeRetrievalResults = retrievalResults == null ? List.of() : retrievalResults;

        StringBuilder prompt = new StringBuilder();
        // 将规则、历史、检索片段和本轮问题分区，降低模型混淆系统约束与用户内容的概率。
        prompt.append("""
                你是个人知识库助手。
                只能基于下面给定的知识库片段回答用户问题。
                如果知识库片段不足以支撑答案，必须明确说明依据不足，不要编造。

                ## 最近对话
                """);

        if (safeHistory.isEmpty()) {
            prompt.append("（无）\n");
        } else {
            for (ConversationMessage message : safeHistory) {
                prompt.append("- ")
                        .append(message.role())
                        .append(": ")
                        .append(message.content())
                        .append('\n');
            }
        }

        prompt.append("""

                ## 知识库片段
                """);

        if (safeRetrievalResults.isEmpty()) {
            prompt.append("（无）\n");
        } else {
            for (int i = 0; i < safeRetrievalResults.size(); i++) {
                RetrievalResult result = safeRetrievalResults.get(i);
                prompt.append('[')
                        .append(i + 1)
                        .append("] filename=")
                        .append(result.filename())
                        .append(", score=")
                        .append(result.score())
                        .append('\n')
                        .append(result.content())
                        .append("\n\n");
            }
        }

        prompt.append("""
                ## 用户问题
                """);
        prompt.append(question).append('\n');
        return prompt.toString();
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
