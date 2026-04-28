package com.yy.agentlab.infrastructure.ai;

import reactor.core.publisher.Flux;

public interface ChatPort {
    String chat(String prompt);

    Flux<String> stream(String prompt);
}
