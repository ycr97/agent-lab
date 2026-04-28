package com.example.javaagent.infrastructure.file;

import com.example.javaagent.domain.document.ParsedDocument;
import com.example.javaagent.domain.document.StoredFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class TikaDocumentParserTest {

    @TempDir
    Path tempDir;

    @Test
    void parsesTextFile() throws Exception {
        Path file = tempDir.resolve("notes.txt");
        Files.writeString(file, "Spring AI Alibaba knowledge base notes");

        TikaDocumentParser parser = new TikaDocumentParser();
        ParsedDocument parsedDocument = parser.parse(new StoredFile("notes.txt", "text/plain", Files.size(file), file));

        assertThat(parsedDocument.text()).contains("Spring AI Alibaba");
    }
}
