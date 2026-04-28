package com.example.javaagent.application;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
    void splitsByWordBudgetWithoutOverlap() {
        ChunkSplitter splitter = new ChunkSplitter(3, 0);

        assertThat(splitter.split("a b c d e f g"))
                .containsExactly("a b c", "d e f", "g");
    }

    @Test
    void ignoresBlankInput() {
        ChunkSplitter splitter = new ChunkSplitter(4, 1);

        assertThat(splitter.split("   \n  "))
                .isEmpty();
    }

    @Test
    void ignoresNullInput() {
        ChunkSplitter splitter = new ChunkSplitter(4, 1);

        assertThat(splitter.split(null))
                .isEmpty();
    }

    @Test
    void splitsExactBoundaryIntoSingleChunk() {
        ChunkSplitter splitter = new ChunkSplitter(4, 1);

        assertThat(splitter.split("a b c d"))
                .containsExactly("a b c d");
    }

    @Test
    void normalizesWhitespaceInChunks() {
        ChunkSplitter splitter = new ChunkSplitter(3, 1);

        assertThat(splitter.split("  alpha\tbeta\n\n gamma   delta  "))
                .containsExactly("alpha beta gamma", "gamma delta");
    }

    @Test
    void rejectsNonPositiveChunkSize() {
        assertThatThrownBy(() -> new ChunkSplitter(0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("chunkSize must be positive");

        assertThatThrownBy(() -> new ChunkSplitter(-1, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("chunkSize must be positive");
    }

    @Test
    void rejectsNegativeOverlap() {
        assertThatThrownBy(() -> new ChunkSplitter(4, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("chunkOverlap must be zero or smaller than chunkSize");
    }

    @Test
    void rejectsOverlapGreaterThanOrEqualToChunkSize() {
        assertThatThrownBy(() -> new ChunkSplitter(4, 4))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("chunkOverlap must be zero or smaller than chunkSize");

        assertThatThrownBy(() -> new ChunkSplitter(4, 5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("chunkOverlap must be zero or smaller than chunkSize");
    }

    @Test
    void returnsImmutableChunks() {
        ChunkSplitter splitter = new ChunkSplitter(4, 1);

        assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> splitter.split("a b c d e").add("extra"));
    }
}
