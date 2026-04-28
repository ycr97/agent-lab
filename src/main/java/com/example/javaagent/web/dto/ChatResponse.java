package com.example.javaagent.web.dto;

import com.example.javaagent.domain.retrieval.Citation;

import java.util.List;

public record ChatResponse(String content, List<Citation> citations) {
}
