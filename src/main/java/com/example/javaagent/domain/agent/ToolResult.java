package com.example.javaagent.domain.agent;

import java.util.Map;

public record ToolResult(boolean success, String content, Map<String, Object> metadata) {
}
