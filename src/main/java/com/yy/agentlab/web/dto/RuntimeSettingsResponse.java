package com.yy.agentlab.web.dto;

import com.yy.agentlab.domain.runtime.RuntimeSettings;

public record RuntimeSettingsResponse(
        int chunkSize,
        int chunkOverlap,
        int topK,
        int historyWindow,
        int embeddingDimensions
) {
    public static RuntimeSettingsResponse from(RuntimeSettings settings) {
        return new RuntimeSettingsResponse(
                settings.chunkSize(),
                settings.chunkOverlap(),
                settings.topK(),
                settings.historyWindow(),
                settings.embeddingDimensions()
        );
    }
}
