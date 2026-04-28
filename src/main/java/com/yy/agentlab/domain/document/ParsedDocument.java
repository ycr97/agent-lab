package com.yy.agentlab.domain.document;

import java.util.Objects;

public record ParsedDocument(String text) {
    public ParsedDocument {
        Objects.requireNonNull(text, "text");
    }
}
