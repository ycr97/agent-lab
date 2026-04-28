package com.example.javaagent.domain.document;

import java.nio.file.Path;

public record StoredFile(String originalFilename, String contentType, long size, Path path) {
}
