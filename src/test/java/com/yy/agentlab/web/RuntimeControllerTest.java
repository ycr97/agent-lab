package com.yy.agentlab.web;

import com.yy.agentlab.application.RuntimeService;
import com.yy.agentlab.domain.runtime.RuntimeSettings;
import com.yy.agentlab.domain.runtime.RuntimeStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RuntimeController.class)
class RuntimeControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    RuntimeService runtimeService;

    @Test
    void returnsRuntimeStatus() throws Exception {
        when(runtimeService.status()).thenReturn(new RuntimeStatus("UP", Map.of("application", "UP"), Instant.parse("2026-05-05T00:00:00Z")));

        mockMvc.perform(get("/api/runtime/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.application").value("UP"));
    }

    @Test
    void returnsRuntimeSettings() throws Exception {
        when(runtimeService.settings()).thenReturn(new RuntimeSettings(1000, 120, 5, 8, 1024));

        mockMvc.perform(get("/api/runtime/settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chunkSize").value(1000))
                .andExpect(jsonPath("$.topK").value(5));
    }
}
