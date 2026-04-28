package com.example.javaagent.domain.agent;

import java.util.Map;
import java.util.Objects;

public record ToolResult(boolean success, String content, Map<String, Object> metadata) {
    public ToolResult {
        Objects.requireNonNull(content, "content");
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }
}
