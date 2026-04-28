package com.example.javaagent.infrastructure.file;

import com.example.javaagent.domain.document.ParsedDocument;
import com.example.javaagent.domain.document.StoredFile;

public interface DocumentParser {
    ParsedDocument parse(StoredFile file);
}
