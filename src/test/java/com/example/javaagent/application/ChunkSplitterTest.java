package com.example.javaagent.application;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ChunkSplitterTest {

    @Test
    void returnsSingleChunkWhenTextIsShorterThanLimit() {
        ChunkSplitter splitter = new ChunkSplitter(10, 2);

        assertThat(splitter.split("alpha beta gamma"))
                .containsExactly("alpha beta gamma");
    }

    @Test
    void splitsByWordBudgetWithOverlap() {
        ChunkSplitter splitter = new ChunkSplitter(4, 1);

        assertThat(splitter.split("a b c d e f g"))
                .containsExactly("a b c d", "d e f g");
    }

    @Test
    void ignoresBlankInput() {
        ChunkSplitter splitter = new ChunkSplitter(4, 1);

        assertThat(splitter.split("   \n  "))
                .isEmpty();
    }
}
