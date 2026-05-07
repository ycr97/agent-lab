package com.yy.agentlab.web.dto;

import com.yy.agentlab.domain.runtime.RuntimeStatus;

import java.time.Instant;
import java.util.Map;

public record RuntimeStatusResponse(String status, Map<String, String> components, Instant checkedAt) {
    public static RuntimeStatusResponse from(RuntimeStatus status) {
        return new RuntimeStatusResponse(status.status(), status.components(), status.checkedAt());
    }
}
