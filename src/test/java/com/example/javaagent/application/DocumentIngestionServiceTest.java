package com.example.javaagent.application;

import com.example.javaagent.config.AppProperties;
import com.example.javaagent.domain.document.DocumentStatus;
import com.example.javaagent.domain.document.KnowledgeDocument;
import com.example.javaagent.domain.document.ParsedDocument;
import com.example.javaagent.domain.document.StoredFile;
import com.example.javaagent.infrastructure.ai.EmbeddingPort;
import com.example.javaagent.infrastructure.file.DocumentParser;
import com.example.javaagent.infrastructure.file.LocalFileStorage;
import com.example.javaagent.infrastructure.persistence.JdbcDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentIngestionServiceTest {

    @Mock
    JdbcDocumentRepository repository;

    @Mock
    LocalFileStorage localFileStorage;

    @Mock
    DocumentParser documentParser;

    @Mock
    EmbeddingPort embeddingPort;

    @Captor
    ArgumentCaptor<Map<String, Object>> metadataCaptor;

    private DocumentIngestionService service;
    private MockMultipartFile multipartFile;
    private StoredFile storedFile;
    private KnowledgeDocument document;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties(
                new AppProperties.Storage("/tmp/java-agent-test"),
                new AppProperties.Rag(2, 0, 3, 0, 1024)
        );
        service = new DocumentIngestionService(repository, localFileStorage, documentParser, embeddingPort, properties);
        multipartFile = new MockMultipartFile("file", "notes.txt", "text/plain", "ignored".getBytes());
        storedFile = new StoredFile("notes.txt", "text/plain", 42L, Path.of("/tmp/java-agent-test/notes.txt"));
        document = new KnowledgeDocument(
                UUID.randomUUID(),
                "notes.txt",
                "text/plain",
                42L,
                "/tmp/java-agent-test/notes.txt",
                DocumentStatus.PENDING,
                null,
                Instant.parse("2026-04-28T00:00:00Z"),
                Instant.parse("2026-04-28T00:00:00Z")
        );
    }

    @Test
    void ingestsDocumentAndStoresChunksInOrder() throws Exception {
        when(localFileStorage.store(multipartFile)).thenReturn(storedFile);
        when(repository.create("notes.txt", "text/plain", 42L, "/tmp/java-agent-test/notes.txt")).thenReturn(document);
        when(documentParser.parse(storedFile)).thenReturn(new ParsedDocument("alpha beta gamma delta epsilon"));
        when(embeddingPort.embedAll(List.of("alpha beta", "gamma delta", "epsilon")))
                .thenReturn(List.of(new float[]{1.0f}, new float[]{2.0f}, new float[]{3.0f}));

        KnowledgeDocument result = service.ingest(multipartFile);

        assertThat(result).isEqualTo(document);
        var ordered = inOrder(repository, documentParser, embeddingPort);
        ordered.verify(repository).create("notes.txt", "text/plain", 42L, "/tmp/java-agent-test/notes.txt");
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.INDEXING, null);
        ordered.verify(documentParser).parse(storedFile);
        ordered.verify(embeddingPort).embedAll(List.of("alpha beta", "gamma delta", "epsilon"));
        ordered.verify(repository).insertChunk(eq(document.id()), eq(0), eq("alpha beta"), eq(2),
                metadataCaptor.capture(), eq(new float[]{1.0f}));
        ordered.verify(repository).insertChunk(eq(document.id()), eq(1), eq("gamma delta"), eq(2),
                metadataCaptor.capture(), eq(new float[]{2.0f}));
        ordered.verify(repository).insertChunk(eq(document.id()), eq(2), eq("epsilon"), eq(1),
                metadataCaptor.capture(), eq(new float[]{3.0f}));
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.READY, null);

        assertThat(metadataCaptor.getAllValues())
                .containsExactly(
                        Map.of("filename", "notes.txt", "chunkIndex", 0),
                        Map.of("filename", "notes.txt", "chunkIndex", 1),
                        Map.of("filename", "notes.txt", "chunkIndex", 2)
                );
    }

    @Test
    void marksDocumentFailedAndRethrowsWhenParsingFailsAfterCreate() throws Exception {
        IllegalStateException parseFailure = new IllegalStateException("parse failed");
        when(localFileStorage.store(multipartFile)).thenReturn(storedFile);
        when(repository.create("notes.txt", "text/plain", 42L, "/tmp/java-agent-test/notes.txt")).thenReturn(document);
        when(documentParser.parse(storedFile)).thenThrow(parseFailure);

        assertThatThrownBy(() -> service.ingest(multipartFile))
                .isSameAs(parseFailure);

        var ordered = inOrder(repository, documentParser);
        ordered.verify(repository).create("notes.txt", "text/plain", 42L, "/tmp/java-agent-test/notes.txt");
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.INDEXING, null);
        ordered.verify(documentParser).parse(storedFile);
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.FAILED, "parse failed");
        verify(repository, never()).insertChunk(any(), any(Integer.class), any(), any(Integer.class), any(), any());
    }
}
