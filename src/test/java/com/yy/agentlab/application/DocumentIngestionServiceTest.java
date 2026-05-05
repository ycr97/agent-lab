package com.yy.agentlab.application;

import com.yy.agentlab.config.AppProperties;
import com.yy.agentlab.domain.document.DocumentStatus;
import com.yy.agentlab.domain.document.KnowledgeDocument;
import com.yy.agentlab.domain.document.ParsedDocument;
import com.yy.agentlab.domain.document.StoredFile;
import com.yy.agentlab.infrastructure.ai.EmbeddingPort;
import com.yy.agentlab.infrastructure.file.DocumentParser;
import com.yy.agentlab.infrastructure.file.LocalFileStorage;
import com.yy.agentlab.infrastructure.persistence.JdbcDocumentRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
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
import static org.mockito.Mockito.doAnswer;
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
    private SimpleMeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties(
                new AppProperties.Storage("/tmp/agent-lab-test"),
                new AppProperties.Rag(2, 0, 3, 0, 1024)
        );
        meterRegistry = new SimpleMeterRegistry();
        service = new DocumentIngestionService(
                repository,
                localFileStorage,
                documentParser,
                embeddingPort,
                properties,
                meterRegistry,
                new org.springframework.transaction.support.TransactionOperations() {
                    @Override
                    public <T> T execute(org.springframework.transaction.support.TransactionCallback<T> action) {
                        return action.doInTransaction(null);
                    }
                }
        );
        multipartFile = new MockMultipartFile("file", "notes.txt", "text/plain", "ignored".getBytes());
        storedFile = new StoredFile("notes.txt", "text/plain", 42L, Path.of("/tmp/agent-lab-test/notes.txt"));
        document = new KnowledgeDocument(
                UUID.randomUUID(),
                "notes.txt",
                "text/plain",
                42L,
                "/tmp/agent-lab-test/notes.txt",
                DocumentStatus.PENDING,
                null,
                Instant.parse("2026-04-28T00:00:00Z"),
                Instant.parse("2026-04-28T00:00:00Z")
        );
    }

    @Test
    void ingestsDocumentAndStoresChunksInOrder() throws Exception {
        when(localFileStorage.store(multipartFile)).thenReturn(storedFile);
        when(repository.create("notes.txt", "text/plain", 42L, "/tmp/agent-lab-test/notes.txt")).thenReturn(document);
        when(documentParser.parse(storedFile)).thenReturn(new ParsedDocument("alpha beta gamma delta epsilon"));
        when(embeddingPort.embedAll(List.of("alpha beta", "gamma delta", "epsilon")))
                .thenReturn(List.of(new float[]{1.0f}, new float[]{2.0f}, new float[]{3.0f}));

        KnowledgeDocument result = service.ingest(multipartFile);

        assertThat(result.id()).isEqualTo(document.id());
        assertThat(result.filename()).isEqualTo(document.filename());
        assertThat(result.contentType()).isEqualTo(document.contentType());
        assertThat(result.fileSize()).isEqualTo(document.fileSize());
        assertThat(result.storagePath()).isEqualTo(document.storagePath());
        assertThat(result.status()).isEqualTo(DocumentStatus.READY);
        assertThat(result.errorMessage()).isNull();
        assertThat(meterRegistry.timer("agent_lab.document.ingest").count()).isEqualTo(1);
        assertThat(meterRegistry.counter("agent_lab.document.ingest.success").count()).isEqualTo(1.0);
        var ordered = inOrder(repository, documentParser, embeddingPort);
        ordered.verify(repository).create("notes.txt", "text/plain", 42L, "/tmp/agent-lab-test/notes.txt");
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
        when(repository.create("notes.txt", "text/plain", 42L, "/tmp/agent-lab-test/notes.txt")).thenReturn(document);
        when(documentParser.parse(storedFile)).thenThrow(parseFailure);

        assertThatThrownBy(() -> service.ingest(multipartFile))
                .isSameAs(parseFailure);

        assertThat(meterRegistry.timer("agent_lab.document.ingest").count()).isEqualTo(1);
        assertThat(meterRegistry.counter("agent_lab.document.ingest.failure").count()).isEqualTo(1.0);
        var ordered = inOrder(repository, documentParser);
        ordered.verify(repository).create("notes.txt", "text/plain", 42L, "/tmp/agent-lab-test/notes.txt");
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.INDEXING, null);
        ordered.verify(documentParser).parse(storedFile);
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.FAILED, "parse failed");
        verify(repository, never()).insertChunk(any(), any(Integer.class), any(), any(Integer.class), any(), any());
    }

    @Test
    void keepsOriginalFailureWhenMarkingFailedAlsoFails() throws Exception {
        IllegalStateException parseFailure = new IllegalStateException("parse failed");
        IllegalStateException statusFailure = new IllegalStateException("status failed");
        when(localFileStorage.store(multipartFile)).thenReturn(storedFile);
        when(repository.create("notes.txt", "text/plain", 42L, "/tmp/agent-lab-test/notes.txt")).thenReturn(document);
        when(documentParser.parse(storedFile)).thenThrow(parseFailure);
        doAnswer(invocation -> {
            if (invocation.getArgument(1) == DocumentStatus.FAILED) {
                throw statusFailure;
            }
            return null;
        }).when(repository).updateStatus(eq(document.id()), any(DocumentStatus.class), any());

        assertThatThrownBy(() -> service.ingest(multipartFile))
                .isSameAs(parseFailure)
                .satisfies(ex -> assertThat(ex.getSuppressed()).containsExactly(statusFailure));

        var ordered = inOrder(repository, documentParser);
        ordered.verify(repository).create("notes.txt", "text/plain", 42L, "/tmp/agent-lab-test/notes.txt");
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.INDEXING, null);
        ordered.verify(documentParser).parse(storedFile);
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.FAILED, "parse failed");
    }

    @Test
    void marksFailedWhenParsedTextHasNoChunks() throws Exception {
        when(localFileStorage.store(multipartFile)).thenReturn(storedFile);
        when(repository.create("notes.txt", "text/plain", 42L, "/tmp/agent-lab-test/notes.txt")).thenReturn(document);
        when(documentParser.parse(storedFile)).thenReturn(new ParsedDocument("   \n\t  "));

        assertThatThrownBy(() -> service.ingest(multipartFile))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("No extractable text");

        var ordered = inOrder(repository, documentParser);
        ordered.verify(repository).create("notes.txt", "text/plain", 42L, "/tmp/agent-lab-test/notes.txt");
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.INDEXING, null);
        ordered.verify(documentParser).parse(storedFile);
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.FAILED, "No extractable text");
        verify(embeddingPort, never()).embedAll(any());
        verify(repository, never()).insertChunk(any(), any(Integer.class), any(), any(Integer.class), any(), any());
    }

    @Test
    void marksFailedWhenEmbeddingCountDoesNotMatchChunks() throws Exception {
        when(localFileStorage.store(multipartFile)).thenReturn(storedFile);
        when(repository.create("notes.txt", "text/plain", 42L, "/tmp/agent-lab-test/notes.txt")).thenReturn(document);
        when(documentParser.parse(storedFile)).thenReturn(new ParsedDocument("alpha beta gamma delta epsilon"));
        when(embeddingPort.embedAll(List.of("alpha beta", "gamma delta", "epsilon")))
                .thenReturn(List.of(new float[]{1.0f}, new float[]{2.0f}));

        assertThatThrownBy(() -> service.ingest(multipartFile))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Embedding count does not match chunk count");

        var ordered = inOrder(repository, documentParser, embeddingPort);
        ordered.verify(repository).create("notes.txt", "text/plain", 42L, "/tmp/agent-lab-test/notes.txt");
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.INDEXING, null);
        ordered.verify(documentParser).parse(storedFile);
        ordered.verify(embeddingPort).embedAll(List.of("alpha beta", "gamma delta", "epsilon"));
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.FAILED,
                "Embedding count does not match chunk count");
        verify(repository, never()).insertChunk(any(), any(Integer.class), any(), any(Integer.class), any(), any());
    }

    @Test
    void retriesExistingDocumentByClearingChunksAndReindexingStoredFile() throws Exception {
        KnowledgeDocument failedDocument = new KnowledgeDocument(
                document.id(),
                document.filename(),
                document.contentType(),
                document.fileSize(),
                document.storagePath(),
                DocumentStatus.FAILED,
                "parse failed",
                document.createdAt(),
                document.updatedAt()
        );
        when(repository.findById(document.id())).thenReturn(java.util.Optional.of(failedDocument));
        when(documentParser.parse(storedFile)).thenReturn(new ParsedDocument("alpha beta gamma"));
        when(embeddingPort.embedAll(List.of("alpha beta", "gamma")))
                .thenReturn(List.of(new float[]{1.0f}, new float[]{2.0f}));

        KnowledgeDocument retried = service.retry(document.id());

        assertThat(retried.status()).isEqualTo(DocumentStatus.READY);
        var ordered = inOrder(repository, documentParser, embeddingPort);
        ordered.verify(repository).findById(document.id());
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.INDEXING, null);
        ordered.verify(documentParser).parse(storedFile);
        ordered.verify(embeddingPort).embedAll(List.of("alpha beta", "gamma"));
        ordered.verify(repository).deleteChunks(document.id());
        ordered.verify(repository).insertChunk(eq(document.id()), eq(0), eq("alpha beta"), eq(2), any(), eq(new float[]{1.0f}));
        ordered.verify(repository).insertChunk(eq(document.id()), eq(1), eq("gamma"), eq(1), any(), eq(new float[]{2.0f}));
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.READY, null);
    }

    @Test
    void rejectsRetryWhenDocumentIsNotFailed() {
        KnowledgeDocument readyDocument = new KnowledgeDocument(
                document.id(),
                document.filename(),
                document.contentType(),
                document.fileSize(),
                document.storagePath(),
                DocumentStatus.READY,
                null,
                document.createdAt(),
                document.updatedAt()
        );
        when(repository.findById(document.id())).thenReturn(java.util.Optional.of(readyDocument));

        assertThatThrownBy(() -> service.retry(document.id()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Document is not failed: " + document.id());

        verify(repository, never()).deleteChunks(any());
        verify(repository, never()).updateStatus(eq(document.id()), any(DocumentStatus.class), any());
        verify(documentParser, never()).parse(any());
        verify(embeddingPort, never()).embedAll(any());
    }

    @Test
    void keepsExistingChunksWhenRetryParsingFails() throws Exception {
        IllegalStateException parseFailure = new IllegalStateException("parse failed again");
        KnowledgeDocument failedDocument = new KnowledgeDocument(
                document.id(),
                document.filename(),
                document.contentType(),
                document.fileSize(),
                document.storagePath(),
                DocumentStatus.FAILED,
                "parse failed",
                document.createdAt(),
                document.updatedAt()
        );
        when(repository.findById(document.id())).thenReturn(java.util.Optional.of(failedDocument));
        when(documentParser.parse(storedFile)).thenThrow(parseFailure);

        assertThatThrownBy(() -> service.retry(document.id()))
                .isSameAs(parseFailure);

        var ordered = inOrder(repository, documentParser);
        ordered.verify(repository).findById(document.id());
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.INDEXING, null);
        ordered.verify(documentParser).parse(storedFile);
        ordered.verify(repository).updateStatus(document.id(), DocumentStatus.FAILED, "parse failed again");
        verify(repository, never()).deleteChunks(any());
        verify(repository, never()).insertChunk(any(), any(Integer.class), any(), any(Integer.class), any(), any());
        verify(embeddingPort, never()).embedAll(any());
    }
}
