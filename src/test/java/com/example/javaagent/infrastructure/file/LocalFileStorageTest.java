package com.example.javaagent.infrastructure.file;

import com.example.javaagent.config.AppProperties;
import com.example.javaagent.domain.document.StoredFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalFileStorageTest {

    @TempDir
    Path tempDir;

    @Test
    void storesAllowedFileAndCreatesDirectory() throws Exception {
        Path storageRoot = tempDir.resolve("uploads");
        LocalFileStorage storage = new LocalFileStorage(appProperties(storageRoot));
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "notes.md",
                "text/markdown",
                "Spring AI Alibaba".getBytes()
        );

        StoredFile storedFile = storage.store(file);

        assertThat(Files.isDirectory(storageRoot)).isTrue();
        assertThat(storedFile.originalFilename()).isEqualTo("notes.md");
        assertThat(storedFile.contentType()).isEqualTo("text/markdown");
        assertThat(storedFile.size()).isEqualTo(file.getSize());
        assertThat(storedFile.path()).startsWith(storageRoot);
        assertThat(storedFile.path().getFileName().toString()).endsWith("-notes.md");
        assertThat(Files.readString(storedFile.path())).isEqualTo("Spring AI Alibaba");
    }

    @Test
    void rejectsUnsupportedContentType() {
        LocalFileStorage storage = new LocalFileStorage(appProperties(tempDir));
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "image.png",
                "image/png",
                "not supported".getBytes()
        );

        assertThatThrownBy(() -> storage.store(file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported content type: image/png");
    }

    @Test
    void sanitizesOriginalFilenameAndPreventsTraversal() throws Exception {
        LocalFileStorage storage = new LocalFileStorage(appProperties(tempDir));
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "../../spring ai.txt",
                "text/plain",
                "safe".getBytes()
        );

        StoredFile storedFile = storage.store(file);

        assertThat(storedFile.originalFilename()).isEqualTo("../../spring ai.txt");
        assertThat(storedFile.path()).startsWith(tempDir);
        assertThat(storedFile.path().getFileName().toString()).endsWith("-spring_ai.txt");
        assertThat(storedFile.path().getParent()).isEqualTo(tempDir);
    }

    private static AppProperties appProperties(Path storageRoot) {
        return new AppProperties(
                new AppProperties.Storage(storageRoot.toString()),
                new AppProperties.Rag(500, 50, 5, 10, 1024)
        );
    }
}
