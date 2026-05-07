package com.yy.agentlab.domain.runtime;

public record RuntimeSettings(
        int chunkSize,
        int chunkOverlap,
        int topK,
        int historyWindow,
        int embeddingDimensions
) {
}
