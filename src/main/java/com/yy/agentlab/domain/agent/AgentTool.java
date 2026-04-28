package com.yy.agentlab.domain.agent;

public interface AgentTool {
    String name();

    String description();

    ToolResult execute(ToolRequest request);
}
