package com.yy.agentlab.domain.agent;

import java.util.Map;

public record ToolRequest(Map<String, Object> arguments) {
    public ToolRequest {
        arguments = arguments == null ? Map.of() : Map.copyOf(arguments);
    }
}
