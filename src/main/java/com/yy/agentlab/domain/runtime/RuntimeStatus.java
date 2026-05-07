package com.yy.agentlab.domain.runtime;

import java.time.Instant;
import java.util.Map;

public record RuntimeStatus(String status, Map<String, String> components, Instant checkedAt) {
    public RuntimeStatus {
        components = components == null ? Map.of() : Map.copyOf(components);
    }
}
