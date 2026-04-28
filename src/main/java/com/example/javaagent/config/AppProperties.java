package com.example.javaagent.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(@Valid @NotNull Storage storage, @Valid @NotNull Rag rag) {

    public record Storage(@NotBlank String baseDir) {
    }

    public record Rag(
            @Min(200) @Max(4000) int chunkSize,
            @Min(0) @Max(1000) int chunkOverlap,
            @Min(1) @Max(20) int topK,
            @Min(0) @Max(50) int historyWindow,
            @Min(1024) @Max(1024) int embeddingDimensions
    ) {
        public Rag {
            if (chunkOverlap >= chunkSize) {
                throw new IllegalArgumentException("chunkOverlap must be less than chunkSize");
            }
        }
    }
}
