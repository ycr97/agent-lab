package com.yy.agentlab.web.dto;

import com.yy.agentlab.domain.retrieval.Citation;

import java.util.List;

public record ChatResponse(String content, List<Citation> citations) {
}
