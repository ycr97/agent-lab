package com.example.javaagent.infrastructure.ai;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class SpringAiEmbeddingPort implements EmbeddingPort {

    private final EmbeddingModel embeddingModel;

    public SpringAiEmbeddingPort(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    @Override
    public float[] embed(String text) {
        requireText(text, "text");
        return embeddingModel.embed(text);
    }

    @Override
    public List<float[]> embedAll(List<String> texts) {
        Objects.requireNonNull(texts, "texts");
        if (texts.isEmpty()) {
            return List.of();
        }
        texts.forEach(text -> requireText(text, "texts element"));
        return embeddingModel.embed(texts);
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
