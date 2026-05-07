package com.yy.agentlab.web;

import com.yy.agentlab.application.RuntimeService;
import com.yy.agentlab.web.dto.RuntimeSettingsResponse;
import com.yy.agentlab.web.dto.RuntimeStatusResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/runtime")
public class RuntimeController {

    private final RuntimeService runtimeService;

    public RuntimeController(RuntimeService runtimeService) {
        this.runtimeService = runtimeService;
    }

    @GetMapping("/status")
    public RuntimeStatusResponse status() {
        return RuntimeStatusResponse.from(runtimeService.status());
    }

    @GetMapping("/settings")
    public RuntimeSettingsResponse settings() {
        return RuntimeSettingsResponse.from(runtimeService.settings());
    }
}
