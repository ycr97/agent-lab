package com.example.javaagent.infrastructure.ai;

import java.util.List;

public interface EmbeddingPort {
    float[] embed(String text);

    List<float[]> embedAll(List<String> texts);
}
