package com.example.javaagent.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(Storage storage, Rag rag) {

    public record Storage(@NotBlank String baseDir) {
    }

    public record Rag(
            @Min(200) @Max(4000) int chunkSize,
            @Min(0) @Max(1000) int chunkOverlap,
            @Min(1) @Max(20) int topK,
            @Min(0) @Max(50) int historyWindow,
            @Min(1) int embeddingDimensions
    ) {
    }
}
