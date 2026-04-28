package com.example.javaagent.application;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ChunkSplitter {

    private final int chunkSize;
    private final int chunkOverlap;

    public ChunkSplitter(int chunkSize, int chunkOverlap) {
        if (chunkSize <= 0) {
            throw new IllegalArgumentException("chunkSize must be positive");
        }
        if (chunkOverlap < 0 || chunkOverlap >= chunkSize) {
            throw new IllegalArgumentException("chunkOverlap must be zero or smaller than chunkSize");
        }
        this.chunkSize = chunkSize;
        this.chunkOverlap = chunkOverlap;
    }

    public List<String> split(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<String> words = Arrays.stream(text.trim().split("\\s+"))
                .filter(word -> !word.isBlank())
                .toList();
        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < words.size()) {
            int end = Math.min(start + chunkSize, words.size());
            chunks.add(String.join(" ", words.subList(start, end)));
            if (end == words.size()) {
                break;
            }
            start = end - chunkOverlap;
        }
        return List.copyOf(chunks);
    }
}
