package com.example.javaagent.infrastructure.file;

import com.example.javaagent.domain.document.ParsedDocument;
import com.example.javaagent.domain.document.StoredFile;
import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;

@Component
public class TikaDocumentParser implements DocumentParser {

    private final Tika tika;

    public TikaDocumentParser() {
        this(new Tika());
    }

    TikaDocumentParser(Tika tika) {
        this.tika = tika;
    }

    @Override
    public ParsedDocument parse(StoredFile file) {
        try (InputStream inputStream = Files.newInputStream(file.path())) {
            return new ParsedDocument(tika.parseToString(inputStream));
        } catch (IOException | TikaException e) {
            // 对外统一暴露解析失败语义，同时保留原始异常便于排查。
            throw new IllegalStateException("Failed to parse document: " + file.path(), e);
        }
    }
}
