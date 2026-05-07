package com.yy.agentlab.application;

import com.yy.agentlab.config.AppProperties;
import com.yy.agentlab.domain.runtime.RuntimeSettings;
import com.yy.agentlab.domain.runtime.RuntimeStatus;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;

@Service
public class RuntimeService {

    private final AppProperties properties;
    private final HealthEndpoint healthEndpoint;

    public RuntimeService(AppProperties properties, HealthEndpoint healthEndpoint) {
        this.properties = properties;
        this.healthEndpoint = healthEndpoint;
    }

    public RuntimeStatus status() {
        String status = healthEndpoint.health().getStatus().getCode();
        return new RuntimeStatus(status, Map.of("application", status), Instant.now());
    }

    public RuntimeSettings settings() {
        AppProperties.Rag rag = properties.rag();
        return new RuntimeSettings(
                rag.chunkSize(),
                rag.chunkOverlap(),
                rag.topK(),
                rag.historyWindow(),
                rag.embeddingDimensions()
        );
    }
}
