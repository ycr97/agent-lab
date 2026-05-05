# AgentLab Vue Workspace Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a production-usable Vue 3 AgentLab workspace with productized backend APIs for chat, knowledge documents, runtime status, and Spring Boot SPA hosting.

**Architecture:** Keep Spring Boot as API/model/RAG owner and add a same-repo `frontend/` Vite app as the UI owner. Backend exposes stable REST/SSE DTOs; frontend uses typed API clients, Pinia stores, Vue Router, and Arco Design Vue in a three-column workbench layout.

**Tech Stack:** Java 21, Spring Boot 3.5, Spring MVC/SSE, JDBC, Flyway, JUnit 5, Testcontainers, Vue 3, Vite, TypeScript, Arco Design Vue, Pinia, Vue Router, Vitest, Vue Test Utils.

---

## File Structure Map

Backend files to modify:

- `src/main/java/com/yy/agentlab/application/KnowledgeBaseService.java` - document list/detail/delete facade.
- `src/main/java/com/yy/agentlab/application/DocumentIngestionService.java` - upload ingestion plus retry existing document.
- `src/main/java/com/yy/agentlab/application/ConversationService.java` - conversation list/detail/messages/delete facade.
- `src/main/java/com/yy/agentlab/application/ChatService.java` - synchronous answer and structured stream events.
- `src/main/java/com/yy/agentlab/infrastructure/persistence/JdbcDocumentRepository.java` - document/chunk query, chunk deletion, document deletion.
- `src/main/java/com/yy/agentlab/infrastructure/persistence/JdbcConversationRepository.java` - conversation query, message query, deletion, updated timestamp.
- `src/main/java/com/yy/agentlab/web/DocumentController.java` - productized document endpoints.
- `src/main/java/com/yy/agentlab/web/ChatController.java` - conversation endpoints and structured SSE.
- `src/main/java/com/yy/agentlab/web/ChatSseStreamSession.java` - named JSON SSE events and cancellation.
- `src/main/java/com/yy/agentlab/web/ApiExceptionHandler.java` - stable error codes.
- `src/main/java/com/yy/agentlab/web/PageController.java` - replace Thymeleaf page rendering with SPA fallback.
- `src/main/java/com/yy/agentlab/web/dto/*.java` - API DTOs.
- `pom.xml` - remove Thymeleaf only after SPA fallback tests pass.

Backend files to create:

- `src/main/java/com/yy/agentlab/application/ChatStreamEvent.java` - typed stream event records.
- `src/main/java/com/yy/agentlab/application/RuntimeService.java` - health/settings read model.
- `src/main/java/com/yy/agentlab/domain/runtime/RuntimeSettings.java` - non-sensitive runtime config.
- `src/main/java/com/yy/agentlab/domain/runtime/RuntimeStatus.java` - component status read model.
- `src/main/java/com/yy/agentlab/web/RuntimeController.java` - `/api/runtime/*`.
- `src/main/java/com/yy/agentlab/web/ApiException.java` - HTTP status + stable API error code.
- `src/main/java/com/yy/agentlab/web/dto/DocumentDetailResponse.java`
- `src/main/java/com/yy/agentlab/web/dto/DocumentChunkResponse.java`
- `src/main/java/com/yy/agentlab/web/dto/ConversationResponse.java`
- `src/main/java/com/yy/agentlab/web/dto/ConversationDetailResponse.java`
- `src/main/java/com/yy/agentlab/web/dto/MessageResponse.java`
- `src/main/java/com/yy/agentlab/web/dto/RuntimeStatusResponse.java`
- `src/main/java/com/yy/agentlab/web/dto/RuntimeSettingsResponse.java`

Frontend files to create:

- `frontend/package.json`
- `frontend/index.html`
- `frontend/vite.config.ts`
- `frontend/tsconfig.json`
- `frontend/tsconfig.node.json`
- `frontend/vitest.config.ts`
- `frontend/src/main.ts`
- `frontend/src/app/App.vue`
- `frontend/src/app/router.ts`
- `frontend/src/app/providers.ts`
- `frontend/src/layouts/WorkbenchLayout.vue`
- `frontend/src/shared/api/client.ts`
- `frontend/src/shared/api/types.ts`
- `frontend/src/shared/api/chatStream.ts`
- `frontend/src/shared/stores/documents.ts`
- `frontend/src/shared/stores/chat.ts`
- `frontend/src/shared/stores/runtime.ts`
- `frontend/src/shared/styles/tokens.css`
- `frontend/src/modules/chat/ChatView.vue`
- `frontend/src/modules/chat/components/ChatComposer.vue`
- `frontend/src/modules/chat/components/MessageList.vue`
- `frontend/src/modules/chat/components/CitationPanel.vue`
- `frontend/src/modules/knowledge/KnowledgeView.vue`
- `frontend/src/modules/knowledge/components/DocumentList.vue`
- `frontend/src/modules/knowledge/components/DocumentDetail.vue`
- `frontend/src/modules/runs/RunsView.vue`
- `frontend/src/modules/settings/SettingsView.vue`
- `frontend/src/test/setup.ts`

---

### Task 1: Backend Document Repository and Service Capabilities

**Files:**
- Modify: `src/main/java/com/yy/agentlab/infrastructure/persistence/JdbcDocumentRepository.java`
- Modify: `src/main/java/com/yy/agentlab/application/KnowledgeBaseService.java`
- Modify: `src/main/java/com/yy/agentlab/application/DocumentIngestionService.java`
- Test: `src/test/java/com/yy/agentlab/infrastructure/persistence/JdbcRepositoryTest.java`
- Test: `src/test/java/com/yy/agentlab/application/DocumentIngestionServiceTest.java`

- [ ] **Step 1: Add repository tests for document detail, chunks, delete, and chunk reset**

Append these tests to `JdbcRepositoryTest`:

```java
@Test
void returnsDocumentWithChunksAndDeletesDocumentCascade() {
    KnowledgeDocument document = documentRepository.create("guide.md", "text/markdown", 30L, "files/guide.md");
    documentRepository.insertChunk(document.id(), 0, "alpha beta", 2, Map.of("filename", "guide.md"), new float[]{0.1f});
    documentRepository.insertChunk(document.id(), 1, "gamma delta", 2, Map.of("filename", "guide.md"), new float[]{0.2f});

    assertThat(documentRepository.findById(document.id())).contains(document);
    assertThat(documentRepository.findChunksByDocumentId(document.id()))
            .extracting(DocumentChunk::chunkIndex)
            .containsExactly(0, 1);

    assertThat(documentRepository.deleteById(document.id())).isTrue();
    assertThat(documentRepository.findById(document.id())).isEmpty();
    Integer chunkCount = jdbcClient.sql("SELECT count(*) FROM document_chunk WHERE document_id = :id")
            .param("id", document.id())
            .query(Integer.class)
            .single();
    assertThat(chunkCount).isZero();
}

@Test
void deletesChunksWithoutDeletingDocumentForRetry() {
    KnowledgeDocument document = documentRepository.create("retry.txt", "text/plain", 20L, "files/retry.txt");
    documentRepository.insertChunk(document.id(), 0, "old chunk", 2, Map.of(), new float[]{0.3f});

    documentRepository.deleteChunks(document.id());
    documentRepository.updateStatus(document.id(), DocumentStatus.INDEXING, null);

    assertThat(documentRepository.findById(document.id())).isPresent();
    assertThat(documentRepository.findChunksByDocumentId(document.id())).isEmpty();
    assertThat(findDocumentStatus(document.id()).status()).isEqualTo(DocumentStatus.INDEXING);
}
```

Add imports:

```java
import com.yy.agentlab.domain.document.DocumentChunk;
```

- [ ] **Step 2: Run repository test and verify it fails**

Run:

```bash
mvn -q -Dtest=JdbcRepositoryTest test
```

Expected: compilation fails because `findById`, `findChunksByDocumentId`, `deleteById`, and `deleteChunks` do not exist.

- [ ] **Step 3: Implement document repository methods**

Add imports to `JdbcDocumentRepository.java`:

```java
import com.yy.agentlab.domain.document.DocumentChunk;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.Optional;
```

Add fields:

```java
private static final TypeReference<Map<String, Object>> METADATA_TYPE = new TypeReference<>() {
};
private static final RowMapper<DocumentChunk> CHUNK_ROW_MAPPER = JdbcDocumentRepository::mapChunk;
```

Add methods:

```java
public Optional<KnowledgeDocument> findById(UUID id) {
    Objects.requireNonNull(id, "id");
    return jdbcClient.sql("""
                    SELECT *
                    FROM knowledge_document
                    WHERE id = :id
                    """)
            .param("id", id)
            .query(DOCUMENT_ROW_MAPPER)
            .optional();
}

public List<DocumentChunk> findChunksByDocumentId(UUID documentId) {
    Objects.requireNonNull(documentId, "documentId");
    return jdbcClient.sql("""
                    SELECT id, document_id, chunk_index, content, token_count, metadata_json, created_at
                    FROM document_chunk
                    WHERE document_id = :documentId
                    ORDER BY chunk_index ASC
                    """)
            .param("documentId", documentId)
            .query(CHUNK_ROW_MAPPER)
            .list();
}

public void deleteChunks(UUID documentId) {
    Objects.requireNonNull(documentId, "documentId");
    jdbcClient.sql("""
                    DELETE FROM document_chunk
                    WHERE document_id = :documentId
                    """)
            .param("documentId", documentId)
            .update();
}

public boolean deleteById(UUID id) {
    Objects.requireNonNull(id, "id");
    int updated = jdbcClient.sql("""
                    DELETE FROM knowledge_document
                    WHERE id = :id
                    """)
            .param("id", id)
            .update();
    return updated > 0;
}
```

Add mapper and JSON reader:

```java
private static DocumentChunk mapChunk(ResultSet rs, int rowNum) throws SQLException {
    return new DocumentChunk(
            rs.getObject("id", UUID.class),
            rs.getObject("document_id", UUID.class),
            rs.getInt("chunk_index"),
            rs.getString("content"),
            rs.getInt("token_count"),
            Map.of(),
            instant(rs, "created_at")
    );
}
```

Then change `mapChunk` to call an instance method by making `CHUNK_ROW_MAPPER` non-static:

```java
private final RowMapper<DocumentChunk> chunkRowMapper = this::mapChunk;
```

Use it in `findChunksByDocumentId`:

```java
.query(chunkRowMapper)
```

Use this mapper:

```java
private DocumentChunk mapChunk(ResultSet rs, int rowNum) throws SQLException {
    return new DocumentChunk(
            rs.getObject("id", UUID.class),
            rs.getObject("document_id", UUID.class),
            rs.getInt("chunk_index"),
            rs.getString("content"),
            rs.getInt("token_count"),
            readJson(rs.getString("metadata_json")),
            instant(rs, "created_at")
    );
}

private Map<String, Object> readJson(String json) {
    try {
        return objectMapper.readValue(json, METADATA_TYPE);
    } catch (JsonProcessingException ex) {
        throw new IllegalStateException("Failed to deserialize chunk metadata_json from JSONB", ex);
    }
}
```

- [ ] **Step 4: Add service methods for document detail/delete**

Replace `KnowledgeBaseService.java` with:

```java
package com.yy.agentlab.application;

import com.yy.agentlab.domain.document.DocumentChunk;
import com.yy.agentlab.domain.document.KnowledgeDocument;
import com.yy.agentlab.infrastructure.persistence.JdbcDocumentRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class KnowledgeBaseService {

    private final JdbcDocumentRepository repository;

    public KnowledgeBaseService(JdbcDocumentRepository repository) {
        this.repository = repository;
    }

    public List<KnowledgeDocument> listDocuments() {
        return repository.findAll();
    }

    public DocumentDetail getDocument(UUID documentId) {
        KnowledgeDocument document = repository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found: " + documentId));
        return new DocumentDetail(document, repository.findChunksByDocumentId(documentId));
    }

    public void deleteDocument(UUID documentId) {
        if (!repository.deleteById(documentId)) {
            throw new IllegalArgumentException("Document not found: " + documentId);
        }
    }

    public record DocumentDetail(KnowledgeDocument document, List<DocumentChunk> chunks) {
        public DocumentDetail {
            chunks = chunks == null ? List.of() : List.copyOf(chunks);
        }
    }
}
```

- [ ] **Step 5: Add failing retry ingestion test**

Append this test to `DocumentIngestionServiceTest`:

```java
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
    ordered.verify(repository).deleteChunks(document.id());
    ordered.verify(repository).updateStatus(document.id(), DocumentStatus.INDEXING, null);
    ordered.verify(documentParser).parse(storedFile);
    ordered.verify(embeddingPort).embedAll(List.of("alpha beta", "gamma"));
    ordered.verify(repository).insertChunk(eq(document.id()), eq(0), eq("alpha beta"), eq(2), any(), eq(new float[]{1.0f}));
    ordered.verify(repository).insertChunk(eq(document.id()), eq(1), eq("gamma"), eq(1), any(), eq(new float[]{2.0f}));
    ordered.verify(repository).updateStatus(document.id(), DocumentStatus.READY, null);
}
```

- [ ] **Step 6: Run retry test and verify it fails**

Run:

```bash
mvn -q -Dtest=DocumentIngestionServiceTest#retriesExistingDocumentByClearingChunksAndReindexingStoredFile test
```

Expected: compilation fails because `retry`, `findById`, and `deleteChunks` are not implemented in the service/repository yet.

- [ ] **Step 7: Refactor ingestion to share indexing and implement retry**

In `DocumentIngestionService.java`, add imports:

```java
import java.nio.file.Path;
import java.util.UUID;
```

Add public method:

```java
public KnowledgeDocument retry(UUID documentId) {
    KnowledgeDocument document = repository.findById(documentId)
            .orElseThrow(() -> new IllegalArgumentException("Document not found: " + documentId));
    Timer.Sample sample = Timer.start(meterRegistry);
    try {
        repository.deleteChunks(document.id());
        repository.updateStatus(document.id(), DocumentStatus.INDEXING, null);
        StoredFile storedFile = new StoredFile(
                document.filename(),
                document.contentType(),
                document.fileSize(),
                Path.of(document.storagePath())
        );
        indexStoredFile(document, storedFile);
        meterRegistry.counter("agent_lab.document.retry.success").increment();
        return readyDocument(document);
    } catch (RuntimeException ex) {
        meterRegistry.counter("agent_lab.document.retry.failure").increment();
        markFailed(document, ex);
        throw ex;
    } finally {
        sample.stop(meterRegistry.timer("agent_lab.document.retry"));
    }
}
```

Extract the shared body from `ingest` into:

```java
private void indexStoredFile(KnowledgeDocument document, StoredFile storedFile) {
    ParsedDocument parsedDocument = documentParser.parse(storedFile);
    ChunkSplitter splitter = new ChunkSplitter(properties.rag().chunkSize(), properties.rag().chunkOverlap());
    List<String> chunks = splitter.split(parsedDocument.text());
    if (chunks.isEmpty()) {
        throw new IllegalStateException("No extractable text");
    }

    List<float[]> embeddings = embeddingPort.embedAll(chunks);
    if (embeddings.size() != chunks.size()) {
        throw new IllegalStateException("Embedding count does not match chunk count");
    }

    for (int index = 0; index < chunks.size(); index++) {
        String content = chunks.get(index);
        repository.insertChunk(
                document.id(),
                index,
                content,
                tokenCount(content),
                Map.of("filename", document.filename(), "chunkIndex", index),
                embeddings.get(index)
        );
    }
    repository.updateStatus(document.id(), DocumentStatus.READY, null);
}
```

In `ingest`, replace parse/split/embed/insert/update block with:

```java
indexStoredFile(document, storedFile);
```

- [ ] **Step 8: Run document tests**

Run:

```bash
mvn -q -Dtest=JdbcRepositoryTest,DocumentIngestionServiceTest test
```

Expected: PASS.

- [ ] **Step 9: Commit document backend foundation**

```bash
git add src/main/java/com/yy/agentlab/infrastructure/persistence/JdbcDocumentRepository.java \
        src/main/java/com/yy/agentlab/application/KnowledgeBaseService.java \
        src/main/java/com/yy/agentlab/application/DocumentIngestionService.java \
        src/test/java/com/yy/agentlab/infrastructure/persistence/JdbcRepositoryTest.java \
        src/test/java/com/yy/agentlab/application/DocumentIngestionServiceTest.java
git commit -m "feat: 补齐文档详情删除和重试能力"
```

---

### Task 2: Backend Conversation Repository and Service Capabilities

**Files:**
- Modify: `src/main/java/com/yy/agentlab/infrastructure/persistence/JdbcConversationRepository.java`
- Modify: `src/main/java/com/yy/agentlab/application/ConversationService.java`
- Test: `src/test/java/com/yy/agentlab/infrastructure/persistence/JdbcRepositoryTest.java`

- [ ] **Step 1: Add failing repository tests**

Append to `JdbcRepositoryTest`:

```java
@Test
void listsFindsMessagesAndDeletesConversations() {
    Conversation first = conversationRepository.create("First chat");
    Conversation second = conversationRepository.create("Second chat");
    ConversationMessage message = conversationRepository.addMessage(
            first.id(),
            MessageRole.USER,
            "question",
            List.of(),
            Map.of()
    );

    assertThat(conversationRepository.findAll())
            .extracting(Conversation::id)
            .contains(first.id(), second.id());
    assertThat(conversationRepository.findById(first.id())).contains(first);
    assertThat(conversationRepository.findMessages(first.id()))
            .extracting(ConversationMessage::id)
            .containsExactly(message.id());

    assertThat(conversationRepository.deleteById(first.id())).isTrue();
    assertThat(conversationRepository.findById(first.id())).isEmpty();
    assertThat(conversationRepository.findMessages(first.id())).isEmpty();
}
```

- [ ] **Step 2: Run conversation repository test and verify it fails**

Run:

```bash
mvn -q -Dtest=JdbcRepositoryTest#listsFindsMessagesAndDeletesConversations test
```

Expected: compilation fails because conversation query/delete methods do not exist.

- [ ] **Step 3: Implement conversation repository query/delete methods**

Add import:

```java
import java.util.Optional;
```

Add methods to `JdbcConversationRepository.java`:

```java
public List<Conversation> findAll() {
    return jdbcClient.sql("""
                    SELECT *
                    FROM conversation
                    ORDER BY updated_at DESC, created_at DESC
                    """)
            .query(this::mapConversation)
            .list();
}

public Optional<Conversation> findById(UUID id) {
    Objects.requireNonNull(id, "id");
    return jdbcClient.sql("""
                    SELECT *
                    FROM conversation
                    WHERE id = :id
                    """)
            .param("id", id)
            .query(this::mapConversation)
            .optional();
}

public List<ConversationMessage> findMessages(UUID conversationId) {
    Objects.requireNonNull(conversationId, "conversationId");
    return jdbcClient.sql("""
                    SELECT *
                    FROM conversation_message
                    WHERE conversation_id = :conversationId
                    ORDER BY sequence ASC
                    """)
            .param("conversationId", conversationId)
            .query(this::mapMessage)
            .list();
}

public boolean deleteById(UUID id) {
    Objects.requireNonNull(id, "id");
    int updated = jdbcClient.sql("""
                    DELETE FROM conversation
                    WHERE id = :id
                    """)
            .param("id", id)
            .update();
    return updated > 0;
}
```

In `addMessage`, after `.single()` store the result and update conversation timestamp:

```java
ConversationMessage message = jdbcClient.sql("""
                INSERT INTO conversation_message
                    (conversation_id, role, content, citations_json, token_usage_json)
                VALUES (
                    :conversationId,
                    :role,
                    :content,
                    CAST(:citationsJson AS jsonb),
                    CAST(:tokenUsageJson AS jsonb)
                )
                RETURNING *
                """)
        .param("conversationId", conversationId)
        .param("role", role.name())
        .param("content", content)
        .param("citationsJson", citationsJson)
        .param("tokenUsageJson", tokenUsageJson)
        .query(this::mapMessage)
        .single();

jdbcClient.sql("""
                UPDATE conversation
                SET updated_at = now()
                WHERE id = :conversationId
                """)
        .param("conversationId", conversationId)
        .update();
return message;
```

- [ ] **Step 4: Expand ConversationService facade**

Replace `ConversationService.java` with:

```java
package com.yy.agentlab.application;

import com.yy.agentlab.domain.conversation.Conversation;
import com.yy.agentlab.domain.conversation.ConversationMessage;
import com.yy.agentlab.infrastructure.persistence.JdbcConversationRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class ConversationService {

    private final JdbcConversationRepository repository;

    public ConversationService(JdbcConversationRepository repository) {
        this.repository = repository;
    }

    public Conversation createConversation() {
        return repository.create("New conversation");
    }

    public List<Conversation> listConversations() {
        return repository.findAll();
    }

    public Conversation getConversation(UUID conversationId) {
        return repository.findById(conversationId)
                .orElseThrow(() -> new IllegalArgumentException("Conversation not found: " + conversationId));
    }

    public List<ConversationMessage> listMessages(UUID conversationId) {
        getConversation(conversationId);
        return repository.findMessages(conversationId);
    }

    public void deleteConversation(UUID conversationId) {
        if (!repository.deleteById(conversationId)) {
            throw new IllegalArgumentException("Conversation not found: " + conversationId);
        }
    }
}
```

- [ ] **Step 5: Run repository tests**

Run:

```bash
mvn -q -Dtest=JdbcRepositoryTest test
```

Expected: PASS.

- [ ] **Step 6: Commit conversation backend foundation**

```bash
git add src/main/java/com/yy/agentlab/infrastructure/persistence/JdbcConversationRepository.java \
        src/main/java/com/yy/agentlab/application/ConversationService.java \
        src/test/java/com/yy/agentlab/infrastructure/persistence/JdbcRepositoryTest.java
git commit -m "feat: 补齐会话查询和删除能力"
```

---

### Task 3: Stable API Errors, DTOs, and REST Controllers

**Files:**
- Create: `src/main/java/com/yy/agentlab/web/ApiException.java`
- Modify: `src/main/java/com/yy/agentlab/web/ApiExceptionHandler.java`
- Create/Modify: `src/main/java/com/yy/agentlab/web/dto/*.java`
- Modify: `src/main/java/com/yy/agentlab/web/DocumentController.java`
- Modify: `src/main/java/com/yy/agentlab/web/ChatController.java`
- Create: `src/test/java/com/yy/agentlab/web/DocumentControllerTest.java`
- Create: `src/test/java/com/yy/agentlab/web/ChatControllerTest.java`
- Modify: `src/test/java/com/yy/agentlab/web/ApiExceptionHandlerTest.java`

- [ ] **Step 1: Add ApiException and update handler tests first**

Create `ApiException.java`:

```java
package com.yy.agentlab.web;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
```

Append to `ApiExceptionHandlerTest`:

```java
@Test
void mapsApiExceptionToConfiguredStatusAndCode() {
    ResponseEntity<ErrorResponse> response = handler.handleApiException(
            new ApiException(HttpStatus.NOT_FOUND, "DOCUMENT_NOT_FOUND", "Document not found")
    );

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(response.getBody())
            .isNotNull()
            .satisfies(body -> {
                assertThat(body.code()).isEqualTo("DOCUMENT_NOT_FOUND");
                assertThat(body.message()).isEqualTo("Document not found");
            });
}
```

- [ ] **Step 2: Run API exception test and verify it fails**

Run:

```bash
mvn -q -Dtest=ApiExceptionHandlerTest#mapsApiExceptionToConfiguredStatusAndCode test
```

Expected: compilation fails because `handleApiException` does not exist.

- [ ] **Step 3: Implement handler method and stable fallback codes**

Add to `ApiExceptionHandler.java`:

```java
@ExceptionHandler(ApiException.class)
ResponseEntity<ErrorResponse> handleApiException(ApiException ex) {
    return ResponseEntity.status(ex.status()).body(ErrorResponse.of(ex.code(), ex.getMessage()));
}
```

Change existing codes to uppercase stable constants:

```java
return ResponseEntity.badRequest().body(ErrorResponse.of("INVALID_REQUEST", ex.getMessage()));
return ResponseEntity.badRequest().body(ErrorResponse.of("VALIDATION_FAILED", "Request validation failed"));
return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorResponse.of("OPERATION_FAILED", ex.getMessage()));
```

Update existing `ApiExceptionHandlerTest` expected codes to `INVALID_REQUEST`, `VALIDATION_FAILED`, and `OPERATION_FAILED`.

- [ ] **Step 4: Add response DTOs**

Create `DocumentChunkResponse.java`:

```java
package com.yy.agentlab.web.dto;

import com.yy.agentlab.domain.document.DocumentChunk;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record DocumentChunkResponse(
        UUID id,
        UUID documentId,
        int chunkIndex,
        String content,
        int tokenCount,
        Map<String, Object> metadata,
        Instant createdAt
) {
    public static DocumentChunkResponse from(DocumentChunk chunk) {
        return new DocumentChunkResponse(
                chunk.id(),
                chunk.documentId(),
                chunk.chunkIndex(),
                chunk.content(),
                chunk.tokenCount(),
                chunk.metadata(),
                chunk.createdAt()
        );
    }
}
```

Create `DocumentDetailResponse.java`:

```java
package com.yy.agentlab.web.dto;

import com.yy.agentlab.application.KnowledgeBaseService;

import java.util.List;

public record DocumentDetailResponse(DocumentResponse document, List<DocumentChunkResponse> chunks) {
    public static DocumentDetailResponse from(KnowledgeBaseService.DocumentDetail detail) {
        return new DocumentDetailResponse(
                DocumentResponse.from(detail.document()),
                detail.chunks().stream().map(DocumentChunkResponse::from).toList()
        );
    }
}
```

Create `ConversationResponse.java`:

```java
package com.yy.agentlab.web.dto;

import com.yy.agentlab.domain.conversation.Conversation;

import java.time.Instant;
import java.util.UUID;

public record ConversationResponse(UUID id, String title, Instant createdAt, Instant updatedAt) {
    public static ConversationResponse from(Conversation conversation) {
        return new ConversationResponse(
                conversation.id(),
                conversation.title(),
                conversation.createdAt(),
                conversation.updatedAt()
        );
    }
}
```

Create `MessageResponse.java`:

```java
package com.yy.agentlab.web.dto;

import com.yy.agentlab.domain.conversation.ConversationMessage;
import com.yy.agentlab.domain.conversation.MessageRole;
import com.yy.agentlab.domain.retrieval.Citation;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MessageResponse(
        UUID id,
        UUID conversationId,
        MessageRole role,
        String content,
        List<Citation> citations,
        Instant createdAt
) {
    public static MessageResponse from(ConversationMessage message) {
        return new MessageResponse(
                message.id(),
                message.conversationId(),
                message.role(),
                message.content(),
                message.citations(),
                message.createdAt()
        );
    }
}
```

Create `ConversationDetailResponse.java`:

```java
package com.yy.agentlab.web.dto;

import com.yy.agentlab.domain.conversation.Conversation;
import com.yy.agentlab.domain.conversation.ConversationMessage;

import java.util.List;

public record ConversationDetailResponse(ConversationResponse conversation, List<MessageResponse> messages) {
    public static ConversationDetailResponse from(Conversation conversation, List<ConversationMessage> messages) {
        return new ConversationDetailResponse(
                ConversationResponse.from(conversation),
                messages.stream().map(MessageResponse::from).toList()
        );
    }
}
```

- [ ] **Step 5: Add controller tests for document endpoints**

Create `DocumentControllerTest.java`:

```java
package com.yy.agentlab.web;

import com.yy.agentlab.application.DocumentIngestionService;
import com.yy.agentlab.application.KnowledgeBaseService;
import com.yy.agentlab.domain.document.DocumentStatus;
import com.yy.agentlab.domain.document.KnowledgeDocument;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DocumentController.class)
class DocumentControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    DocumentIngestionService ingestionService;

    @MockitoBean
    KnowledgeBaseService knowledgeBaseService;

    @Test
    void listsDocuments() throws Exception {
        KnowledgeDocument document = document();
        when(knowledgeBaseService.listDocuments()).thenReturn(List.of(document));

        mockMvc.perform(get("/api/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(document.id().toString()))
                .andExpect(jsonPath("$[0].filename").value("notes.md"));
    }

    @Test
    void deletesDocument() throws Exception {
        UUID documentId = UUID.randomUUID();

        mockMvc.perform(delete("/api/documents/{documentId}", documentId))
                .andExpect(status().isNoContent());

        verify(knowledgeBaseService).deleteDocument(documentId);
    }

    @Test
    void retriesDocument() throws Exception {
        KnowledgeDocument document = document();
        when(ingestionService.retry(document.id())).thenReturn(document);

        mockMvc.perform(post("/api/documents/{documentId}/retry", document.id())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(document.id().toString()))
                .andExpect(jsonPath("$.status").value("READY"));
    }

    private static KnowledgeDocument document() {
        return new KnowledgeDocument(
                UUID.randomUUID(),
                "notes.md",
                "text/markdown",
                128,
                "files/notes.md",
                DocumentStatus.READY,
                null,
                Instant.parse("2026-05-05T00:00:00Z"),
                Instant.parse("2026-05-05T00:00:00Z")
        );
    }
}
```

- [ ] **Step 6: Implement document controller endpoints**

Modify `DocumentController.java`:

```java
@GetMapping("/{documentId}")
public DocumentDetailResponse get(@PathVariable UUID documentId) {
    return DocumentDetailResponse.from(knowledgeBaseService.getDocument(documentId));
}

@DeleteMapping("/{documentId}")
@ResponseStatus(HttpStatus.NO_CONTENT)
public void delete(@PathVariable UUID documentId) {
    knowledgeBaseService.deleteDocument(documentId);
}

@PostMapping("/{documentId}/retry")
public DocumentResponse retry(@PathVariable UUID documentId) {
    return DocumentResponse.from(ingestionService.retry(documentId));
}
```

Add imports:

```java
import com.yy.agentlab.web.dto.DocumentDetailResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseStatus;
```

- [ ] **Step 7: Add controller tests for conversation endpoints**

Create `ChatControllerTest.java` with tests for list/detail/messages/delete:

```java
package com.yy.agentlab.web;

import com.yy.agentlab.application.ChatService;
import com.yy.agentlab.application.ConversationService;
import com.yy.agentlab.domain.conversation.Conversation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ChatController.class)
class ChatControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ConversationService conversationService;

    @MockitoBean
    ChatService chatService;

    @Test
    void listsConversations() throws Exception {
        Conversation conversation = conversation();
        when(conversationService.listConversations()).thenReturn(List.of(conversation));

        mockMvc.perform(get("/api/conversations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(conversation.id().toString()))
                .andExpect(jsonPath("$[0].title").value("New conversation"));
    }

    @Test
    void returnsConversationDetail() throws Exception {
        Conversation conversation = conversation();
        when(conversationService.getConversation(conversation.id())).thenReturn(conversation);
        when(conversationService.listMessages(conversation.id())).thenReturn(List.of());

        mockMvc.perform(get("/api/conversations/{conversationId}", conversation.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversation.id").value(conversation.id().toString()))
                .andExpect(jsonPath("$.messages").isArray());
    }

    @Test
    void deletesConversation() throws Exception {
        UUID conversationId = UUID.randomUUID();

        mockMvc.perform(delete("/api/conversations/{conversationId}", conversationId))
                .andExpect(status().isNoContent());

        verify(conversationService).deleteConversation(conversationId);
    }

    private static Conversation conversation() {
        return new Conversation(
                UUID.randomUUID(),
                "New conversation",
                Instant.parse("2026-05-05T00:00:00Z"),
                Instant.parse("2026-05-05T00:00:00Z")
        );
    }
}
```

- [ ] **Step 8: Implement conversation endpoints**

Add to `ChatController.java`:

```java
@GetMapping
public List<ConversationResponse> listConversations() {
    return conversationService.listConversations().stream()
            .map(ConversationResponse::from)
            .toList();
}

@GetMapping("/{conversationId}")
public ConversationDetailResponse getConversation(@PathVariable UUID conversationId) {
    return ConversationDetailResponse.from(
            conversationService.getConversation(conversationId),
            conversationService.listMessages(conversationId)
    );
}

@GetMapping("/{conversationId}/messages")
public List<MessageResponse> listMessages(@PathVariable UUID conversationId) {
    return conversationService.listMessages(conversationId).stream()
            .map(MessageResponse::from)
            .toList();
}

@DeleteMapping("/{conversationId}")
@ResponseStatus(HttpStatus.NO_CONTENT)
public void deleteConversation(@PathVariable UUID conversationId) {
    conversationService.deleteConversation(conversationId);
}
```

Add imports:

```java
import com.yy.agentlab.web.dto.ConversationDetailResponse;
import com.yy.agentlab.web.dto.ConversationResponse;
import com.yy.agentlab.web.dto.MessageResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import java.util.List;
```

- [ ] **Step 9: Run web controller tests**

Run:

```bash
mvn -q -Dtest=ApiExceptionHandlerTest,DocumentControllerTest,ChatControllerTest test
```

Expected: PASS.

- [ ] **Step 10: Commit REST API layer**

```bash
git add src/main/java/com/yy/agentlab/web \
        src/test/java/com/yy/agentlab/web/ApiExceptionHandlerTest.java \
        src/test/java/com/yy/agentlab/web/DocumentControllerTest.java \
        src/test/java/com/yy/agentlab/web/ChatControllerTest.java
git commit -m "feat: 添加工作台 REST API"
```

---

### Task 4: Structured Chat SSE Events

**Files:**
- Create: `src/main/java/com/yy/agentlab/application/ChatStreamEvent.java`
- Modify: `src/main/java/com/yy/agentlab/application/ChatService.java`
- Modify: `src/main/java/com/yy/agentlab/web/ChatSseStreamSession.java`
- Modify: `src/main/java/com/yy/agentlab/web/ChatController.java`
- Test: `src/test/java/com/yy/agentlab/application/ChatServiceTest.java`
- Test: `src/test/java/com/yy/agentlab/web/ChatSseStreamSessionTest.java`

- [ ] **Step 1: Add stream event type**

Create `ChatStreamEvent.java`:

```java
package com.yy.agentlab.application;

import com.yy.agentlab.domain.retrieval.Citation;

import java.util.List;
import java.util.UUID;

public sealed interface ChatStreamEvent permits
        ChatStreamEvent.RetrievalStarted,
        ChatStreamEvent.RetrievalCompleted,
        ChatStreamEvent.Token,
        ChatStreamEvent.Completed {

    String eventName();

    record RetrievalStarted() implements ChatStreamEvent {
        @Override
        public String eventName() {
            return "retrieval_started";
        }
    }

    record RetrievalCompleted(List<Citation> citations) implements ChatStreamEvent {
        public RetrievalCompleted {
            citations = citations == null ? List.of() : List.copyOf(citations);
        }

        @Override
        public String eventName() {
            return "retrieval_completed";
        }
    }

    record Token(String content) implements ChatStreamEvent {
        @Override
        public String eventName() {
            return "token";
        }
    }

    record Completed(UUID messageId, List<Citation> citations) implements ChatStreamEvent {
        public Completed {
            citations = citations == null ? List.of() : List.copyOf(citations);
        }

        @Override
        public String eventName() {
            return "completed";
        }
    }
}
```

- [ ] **Step 2: Add failing ChatService structured stream test**

Append to `ChatServiceTest`:

```java
@Test
void streamAnswerEventsEmitsRetrievalCitationsTokensAndCompletedMessageId() {
    ConversationMessage assistant = new ConversationMessage(
            UUID.randomUUID(),
            conversationId,
            MessageRole.ASSISTANT,
            "Hello world",
            List.of(),
            Map.of(),
            Instant.parse("2026-05-05T00:00:00Z")
    );
    when(repository.findRecentMessages(conversationId, 2)).thenReturn(List.of(oldHistory));
    when(knowledgeRetriever.retrieve("本轮问题", 3)).thenReturn(List.of(retrievalResult));
    when(promptFactory.buildAnswerPrompt(anyList(), anyList(), eq("本轮问题"))).thenReturn("prompt");
    when(chatPort.stream("prompt")).thenReturn(Flux.just("Hello", " ", "world"));
    when(repository.addMessage(eq(conversationId), eq(MessageRole.ASSISTANT), eq("Hello world"), anyList(), eq(Map.of())))
            .thenReturn(assistant);

    List<ChatStreamEvent> events = chatService.streamAnswerEvents(conversationId, "本轮问题").collectList().block();

    assertThat(events).hasSize(5);
    assertThat(events.get(0)).isInstanceOf(ChatStreamEvent.RetrievalStarted.class);
    assertThat(events.get(1)).isInstanceOf(ChatStreamEvent.RetrievalCompleted.class);
    assertThat(events.get(2)).isEqualTo(new ChatStreamEvent.Token("Hello"));
    assertThat(events.get(3)).isEqualTo(new ChatStreamEvent.Token(" "));
    assertThat(events.get(4)).isInstanceOf(ChatStreamEvent.Completed.class);
    assertThat(((ChatStreamEvent.Completed) events.get(4)).messageId()).isEqualTo(assistant.id());
}
```

Add import:

```java
import com.yy.agentlab.application.ChatStreamEvent;
```

- [ ] **Step 3: Run structured stream test and verify it fails**

Run:

```bash
mvn -q -Dtest=ChatServiceTest#streamAnswerEventsEmitsRetrievalCitationsTokensAndCompletedMessageId test
```

Expected: compilation fails because `streamAnswerEvents` does not exist.

- [ ] **Step 4: Implement streamAnswerEvents without removing streamAnswer yet**

Add to `ChatService.java`:

```java
public Flux<ChatStreamEvent> streamAnswerEvents(UUID conversationId, String message) {
    validateInput(conversationId, message);
    return Flux.defer(() -> {
        StringBuilder answer = new StringBuilder();
        PromptContext context = preparePrompt(conversationId, message);
        Flux<ChatStreamEvent> tokens = chatPort.stream(context.prompt())
                .doOnNext(answer::append)
                .map(ChatStreamEvent.Token::new);

        return Flux.concat(
                Flux.just(new ChatStreamEvent.RetrievalStarted(), new ChatStreamEvent.RetrievalCompleted(context.citations())),
                tokens,
                Flux.defer(() -> {
                    String content = answer.toString();
                    requireNonBlankResponse(content);
                    ConversationMessage assistant = repository.addMessage(
                            conversationId,
                            MessageRole.ASSISTANT,
                            content,
                            context.citations(),
                            Map.of()
                    );
                    return Flux.just(new ChatStreamEvent.Completed(assistant.id(), context.citations()));
                })
        );
    });
}
```

Add import:

```java
import com.yy.agentlab.domain.conversation.ConversationMessage;
```

Keep existing `streamAnswer` temporarily for compatibility with existing tests.

- [ ] **Step 5: Update SSE session to send JSON payloads**

Change `ChatSseStreamSession.java` constructor to accept `ObjectMapper`:

```java
private final ObjectMapper objectMapper;

ChatSseStreamSession(SseEmitter emitter, ObjectMapper objectMapper) {
    this.emitter = Objects.requireNonNull(emitter, "emitter");
    this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
    this.emitter.onTimeout(this::terminateFromEmitter);
    this.emitter.onCompletion(this::terminateFromEmitter);
    this.emitter.onError(error -> terminateFromEmitter());
}
```

Add import:

```java
import com.fasterxml.jackson.databind.ObjectMapper;
```

Replace token-specific methods with:

```java
boolean sendEvent(String name, Object data) {
    if (terminated.get()) {
        return false;
    }
    try {
        emitter.send(SseEmitter.event().name(name).data(objectMapper.writeValueAsString(data)));
        return true;
    } catch (IOException | IllegalStateException exception) {
        terminateWithSendFailure(exception);
        return false;
    }
}

void completeWithStreamError(Throwable error) {
    if (!terminated.compareAndSet(false, true)) {
        return;
    }
    disposeUpstream();
    try {
        emitter.send(SseEmitter.event().name("error").data(objectMapper.writeValueAsString(Map.of(
                "code", "CHAT_STREAM_FAILED",
                "message", errorMessage(error)
        ))));
        emitter.completeWithError(error);
    } catch (IOException | IllegalStateException exception) {
        emitter.completeWithError(exception);
    }
}
```

Add import:

```java
import java.util.Map;
```

Keep `completeStream()` as the connection close method without sending a second completed event:

```java
void completeStream() {
    if (!terminated.compareAndSet(false, true)) {
        return;
    }
    disposeUpstream();
    emitter.complete();
}
```

- [ ] **Step 6: Update ChatController SSE subscription**

Inject `ObjectMapper`:

```java
private final ObjectMapper objectMapper;

public ChatController(ConversationService conversationService, ChatService chatService, ObjectMapper objectMapper) {
    this.conversationService = conversationService;
    this.chatService = chatService;
    this.objectMapper = objectMapper;
}
```

Change stream method setup:

```java
ChatSseStreamSession session = new ChatSseStreamSession(emitter, objectMapper);

chatService.streamAnswerEvents(conversationId, request.message())
        .subscribe(new BaseSubscriber<>() {
            @Override
            protected void hookOnSubscribe(org.reactivestreams.Subscription subscription) {
                session.bind(this);
                subscription.request(Long.MAX_VALUE);
            }

            @Override
            protected void hookOnNext(ChatStreamEvent event) {
                session.sendEvent(event.eventName(), event);
            }

            @Override
            protected void hookOnError(Throwable throwable) {
                session.completeWithStreamError(throwable);
            }

            @Override
            protected void hookOnComplete() {
                session.completeStream();
            }
        });
```

Remove the old `sendRetrievalStarted()` pre-send guard; `RetrievalStarted` now comes from the stream.

Add imports:

```java
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yy.agentlab.application.ChatStreamEvent;
```

- [ ] **Step 7: Update ChatSseStreamSession tests**

In `ChatSseStreamSessionTest`, construct sessions with:

```java
ChatSseStreamSession session = new ChatSseStreamSession(emitter, new com.fasterxml.jackson.databind.ObjectMapper());
```

Replace calls:

```java
assertThat(session.sendEvent("retrieval_started", Map.of("status", "started"))).isTrue();
session.sendEvent("token", Map.of("content", "hello"));
```

Add import:

```java
import java.util.Map;
```

- [ ] **Step 8: Run stream tests**

Run:

```bash
mvn -q -Dtest=ChatServiceTest,ChatSseStreamSessionTest,ChatControllerTest test
```

Expected: PASS.

- [ ] **Step 9: Commit structured SSE**

```bash
git add src/main/java/com/yy/agentlab/application/ChatService.java \
        src/main/java/com/yy/agentlab/application/ChatStreamEvent.java \
        src/main/java/com/yy/agentlab/web/ChatController.java \
        src/main/java/com/yy/agentlab/web/ChatSseStreamSession.java \
        src/test/java/com/yy/agentlab/application/ChatServiceTest.java \
        src/test/java/com/yy/agentlab/web/ChatSseStreamSessionTest.java \
        src/test/java/com/yy/agentlab/web/ChatControllerTest.java
git commit -m "feat: 添加结构化聊天流事件"
```

---

### Task 5: Runtime APIs and SPA Fallback

**Files:**
- Create: `src/main/java/com/yy/agentlab/domain/runtime/RuntimeStatus.java`
- Create: `src/main/java/com/yy/agentlab/domain/runtime/RuntimeSettings.java`
- Create: `src/main/java/com/yy/agentlab/application/RuntimeService.java`
- Create: `src/main/java/com/yy/agentlab/web/RuntimeController.java`
- Create: `src/main/java/com/yy/agentlab/web/dto/RuntimeStatusResponse.java`
- Create: `src/main/java/com/yy/agentlab/web/dto/RuntimeSettingsResponse.java`
- Modify: `src/main/java/com/yy/agentlab/web/PageController.java`
- Modify: `pom.xml`
- Test: `src/test/java/com/yy/agentlab/web/RuntimeControllerTest.java`
- Test: `src/test/java/com/yy/agentlab/web/PageControllerTest.java`

- [ ] **Step 1: Add runtime read models**

Create `RuntimeStatus.java`:

```java
package com.yy.agentlab.domain.runtime;

import java.time.Instant;
import java.util.Map;

public record RuntimeStatus(String status, Map<String, String> components, Instant checkedAt) {
    public RuntimeStatus {
        components = components == null ? Map.of() : Map.copyOf(components);
    }
}
```

Create `RuntimeSettings.java`:

```java
package com.yy.agentlab.domain.runtime;

public record RuntimeSettings(
        int chunkSize,
        int chunkOverlap,
        int topK,
        int historyWindow,
        int embeddingDimensions
) {
}
```

Create `RuntimeService.java`:

```java
package com.yy.agentlab.application;

import com.yy.agentlab.config.AppProperties;
import com.yy.agentlab.domain.runtime.RuntimeSettings;
import com.yy.agentlab.domain.runtime.RuntimeStatus;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;

@Service
public class RuntimeService {

    private final AppProperties properties;
    private final HealthEndpoint healthEndpoint;

    public RuntimeService(AppProperties properties, HealthEndpoint healthEndpoint) {
        this.properties = properties;
        this.healthEndpoint = healthEndpoint;
    }

    public RuntimeStatus status() {
        String status = healthEndpoint.health().getStatus().getCode();
        return new RuntimeStatus(status, Map.of("application", status), Instant.now());
    }

    public RuntimeSettings settings() {
        AppProperties.Rag rag = properties.rag();
        return new RuntimeSettings(
                rag.chunkSize(),
                rag.chunkOverlap(),
                rag.topK(),
                rag.historyWindow(),
                rag.embeddingDimensions()
        );
    }
}
```

- [ ] **Step 2: Add runtime DTOs and controller**

Create `RuntimeStatusResponse.java`:

```java
package com.yy.agentlab.web.dto;

import com.yy.agentlab.domain.runtime.RuntimeStatus;

import java.time.Instant;
import java.util.Map;

public record RuntimeStatusResponse(String status, Map<String, String> components, Instant checkedAt) {
    public static RuntimeStatusResponse from(RuntimeStatus status) {
        return new RuntimeStatusResponse(status.status(), status.components(), status.checkedAt());
    }
}
```

Create `RuntimeSettingsResponse.java`:

```java
package com.yy.agentlab.web.dto;

import com.yy.agentlab.domain.runtime.RuntimeSettings;

public record RuntimeSettingsResponse(
        int chunkSize,
        int chunkOverlap,
        int topK,
        int historyWindow,
        int embeddingDimensions
) {
    public static RuntimeSettingsResponse from(RuntimeSettings settings) {
        return new RuntimeSettingsResponse(
                settings.chunkSize(),
                settings.chunkOverlap(),
                settings.topK(),
                settings.historyWindow(),
                settings.embeddingDimensions()
        );
    }
}
```

Create `RuntimeController.java`:

```java
package com.yy.agentlab.web;

import com.yy.agentlab.application.RuntimeService;
import com.yy.agentlab.web.dto.RuntimeSettingsResponse;
import com.yy.agentlab.web.dto.RuntimeStatusResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/runtime")
public class RuntimeController {

    private final RuntimeService runtimeService;

    public RuntimeController(RuntimeService runtimeService) {
        this.runtimeService = runtimeService;
    }

    @GetMapping("/status")
    public RuntimeStatusResponse status() {
        return RuntimeStatusResponse.from(runtimeService.status());
    }

    @GetMapping("/settings")
    public RuntimeSettingsResponse settings() {
        return RuntimeSettingsResponse.from(runtimeService.settings());
    }
}
```

- [ ] **Step 3: Add runtime controller test**

Create `RuntimeControllerTest.java`:

```java
package com.yy.agentlab.web;

import com.yy.agentlab.application.RuntimeService;
import com.yy.agentlab.domain.runtime.RuntimeSettings;
import com.yy.agentlab.domain.runtime.RuntimeStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RuntimeController.class)
class RuntimeControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    RuntimeService runtimeService;

    @Test
    void returnsRuntimeStatus() throws Exception {
        when(runtimeService.status()).thenReturn(new RuntimeStatus("UP", Map.of("application", "UP"), Instant.parse("2026-05-05T00:00:00Z")));

        mockMvc.perform(get("/api/runtime/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.application").value("UP"));
    }

    @Test
    void returnsRuntimeSettings() throws Exception {
        when(runtimeService.settings()).thenReturn(new RuntimeSettings(1000, 120, 5, 8, 1024));

        mockMvc.perform(get("/api/runtime/settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chunkSize").value(1000))
                .andExpect(jsonPath("$.topK").value(5));
    }
}
```

- [ ] **Step 4: Replace PageController with SPA fallback**

Replace `PageController.java` with:

```java
package com.yy.agentlab.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {

    @GetMapping(value = {
            "/",
            "/chat",
            "/knowledge",
            "/runs",
            "/settings",
            "/chat/{path:[^\\.]*}",
            "/knowledge/{path:[^\\.]*}",
            "/runs/{path:[^\\.]*}",
            "/settings/{path:[^\\.]*}"
    })
    public String spa() {
        return "forward:/index.html";
    }
}
```

- [ ] **Step 5: Update PageControllerTest for SPA fallback**

Replace `PageControllerTest.java` with:

```java
package com.yy.agentlab.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PageController.class)
class PageControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void forwardsWorkspaceRoutesToSpaIndex() throws Exception {
        mockMvc.perform(get("/chat"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));

        mockMvc.perform(get("/knowledge/documents"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }
}
```

- [ ] **Step 6: Remove Thymeleaf dependency and templates**

In `pom.xml`, remove:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-thymeleaf</artifactId>
</dependency>
```

Delete:

```text
src/main/resources/templates/index.html
src/main/resources/templates/document.html
src/main/resources/static/app.css
```

Do not remove `src/main/resources/static/` directory if the frontend build task will copy into it later.

- [ ] **Step 7: Run runtime and page tests**

Run:

```bash
mvn -q -Dtest=RuntimeControllerTest,PageControllerTest test
```

Expected: PASS.

- [ ] **Step 8: Commit runtime and SPA hosting backend**

```bash
git add pom.xml \
        src/main/java/com/yy/agentlab/domain/runtime \
        src/main/java/com/yy/agentlab/application/RuntimeService.java \
        src/main/java/com/yy/agentlab/web/RuntimeController.java \
        src/main/java/com/yy/agentlab/web/PageController.java \
        src/main/java/com/yy/agentlab/web/dto/RuntimeStatusResponse.java \
        src/main/java/com/yy/agentlab/web/dto/RuntimeSettingsResponse.java \
        src/test/java/com/yy/agentlab/web/RuntimeControllerTest.java \
        src/test/java/com/yy/agentlab/web/PageControllerTest.java \
        src/main/resources/templates/index.html \
        src/main/resources/templates/document.html \
        src/main/resources/static/app.css
git commit -m "feat: 添加运行状态接口和 SPA 托管"
```

---

### Task 6: Vue 3 Frontend Scaffold

**Files:**
- Create: `frontend/package.json`
- Create: `frontend/index.html`
- Create: `frontend/vite.config.ts`
- Create: `frontend/tsconfig.json`
- Create: `frontend/tsconfig.node.json`
- Create: `frontend/vitest.config.ts`
- Create: `frontend/src/main.ts`
- Create: `frontend/src/app/App.vue`
- Create: `frontend/src/app/router.ts`
- Create: `frontend/src/app/providers.ts`
- Create: `frontend/src/test/setup.ts`
- Create: `frontend/src/shared/styles/tokens.css`

- [ ] **Step 1: Create package manifest**

Create `frontend/package.json`:

```json
{
  "name": "agent-lab-frontend",
  "private": true,
  "version": "0.0.1",
  "type": "module",
  "scripts": {
    "dev": "vite --host 127.0.0.1",
    "build": "vue-tsc --noEmit && vite build",
    "typecheck": "vue-tsc --noEmit",
    "test": "vitest run",
    "test:watch": "vitest"
  },
  "dependencies": {
    "@arco-design/web-vue": "^2.57.0",
    "@vueuse/core": "^13.0.0",
    "pinia": "^3.0.0",
    "vue": "^3.5.0",
    "vue-router": "^4.5.0"
  },
  "devDependencies": {
    "@vitejs/plugin-vue": "^5.2.0",
    "@vue/test-utils": "^2.4.6",
    "jsdom": "^26.0.0",
    "typescript": "^5.8.0",
    "vite": "^6.0.0",
    "vitest": "^3.0.0",
    "vue-tsc": "^2.2.0"
  }
}
```

- [ ] **Step 2: Create Vite and TypeScript config**

Create `frontend/vite.config.ts`:

```ts
import { fileURLToPath, URL } from 'node:url'
import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  },
  build: {
    outDir: '../src/main/resources/static',
    emptyOutDir: true
  }
})
```

Create `frontend/tsconfig.json`:

```json
{
  "compilerOptions": {
    "target": "ES2022",
    "module": "ESNext",
    "moduleResolution": "Bundler",
    "strict": true,
    "jsx": "preserve",
    "resolveJsonModule": true,
    "isolatedModules": true,
    "noEmit": true,
    "lib": ["ES2022", "DOM", "DOM.Iterable"],
    "types": ["vitest/globals"],
    "baseUrl": ".",
    "paths": {
      "@/*": ["src/*"]
    }
  },
  "include": ["src/**/*.ts", "src/**/*.vue"],
  "references": [{ "path": "./tsconfig.node.json" }]
}
```

Create `frontend/tsconfig.node.json`:

```json
{
  "compilerOptions": {
    "composite": true,
    "module": "ESNext",
    "moduleResolution": "Bundler",
    "allowSyntheticDefaultImports": true
  },
  "include": ["vite.config.ts", "vitest.config.ts"]
}
```

Create `frontend/vitest.config.ts`:

```ts
import { fileURLToPath, URL } from 'node:url'
import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    globals: true
  }
})
```

- [ ] **Step 3: Create app entry**

Create `frontend/index.html`:

```html
<!doctype html>
<html lang="zh-CN">
  <head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    <title>AgentLab</title>
  </head>
  <body>
    <div id="app"></div>
    <script type="module" src="/src/main.ts"></script>
  </body>
</html>
```

Create `frontend/src/app/providers.ts`:

```ts
import ArcoVue from '@arco-design/web-vue'
import ArcoVueIcon from '@arco-design/web-vue/es/icon'
import { createPinia } from 'pinia'
import type { App } from 'vue'

export function installProviders(app: App<Element>) {
  app.use(createPinia())
  app.use(ArcoVue)
  app.use(ArcoVueIcon)
}
```

Create `frontend/src/main.ts`:

```ts
import { createApp } from 'vue'
import '@arco-design/web-vue/dist/arco.css'
import '@/shared/styles/tokens.css'
import App from '@/app/App.vue'
import { router } from '@/app/router'
import { installProviders } from '@/app/providers'

const app = createApp(App)
installProviders(app)
app.use(router)
app.mount('#app')
```

Create `frontend/src/app/App.vue`:

```vue
<template>
  <router-view />
</template>
```

Create `frontend/src/test/setup.ts`:

```ts
import { config } from '@vue/test-utils'

config.global.stubs = {
  teleport: true
}
```

Create `frontend/src/shared/styles/tokens.css`:

```css
:root {
  color-scheme: light;
  --agent-bg: #f6f8fb;
  --agent-panel: #ffffff;
  --agent-sidebar: #101828;
  --agent-text: #172033;
  --agent-muted: #667085;
  --agent-line: #e4e7ec;
  --agent-accent: #2f6fec;
  --agent-danger: #d92d20;
  --agent-success: #12a150;
}

* {
  box-sizing: border-box;
}

body {
  margin: 0;
  min-height: 100vh;
  background: var(--agent-bg);
  color: var(--agent-text);
  font-family: Inter, ui-sans-serif, system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
  letter-spacing: 0;
}

#app {
  min-height: 100vh;
}
```

- [ ] **Step 4: Create initial router**

Create `frontend/src/app/router.ts`:

```ts
import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'

const routes: RouteRecordRaw[] = [
  { path: '/', redirect: '/chat' },
  {
    path: '/chat',
    name: 'chat',
    component: () => import('@/modules/chat/ChatView.vue'),
    meta: { label: 'Chat', requiresAuth: false, permission: 'chat:read' }
  },
  {
    path: '/knowledge',
    name: 'knowledge',
    component: () => import('@/modules/knowledge/KnowledgeView.vue'),
    meta: { label: 'Knowledge', requiresAuth: false, permission: 'knowledge:read' }
  },
  {
    path: '/runs',
    name: 'runs',
    component: () => import('@/modules/runs/RunsView.vue'),
    meta: { label: 'Runs', requiresAuth: false, permission: 'runtime:read' }
  },
  {
    path: '/settings',
    name: 'settings',
    component: () => import('@/modules/settings/SettingsView.vue'),
    meta: { label: 'Settings', requiresAuth: false, permission: 'settings:read' }
  }
]

export const router = createRouter({
  history: createWebHistory(),
  routes
})
```

Create initial route views for referenced modules; later module tasks replace their body with complete UI:

```vue
<template>
  <div>{{ title }}</div>
</template>

<script setup lang="ts">
defineProps<{ title?: string }>()
</script>
```

Use actual filenames:

- `frontend/src/modules/chat/ChatView.vue` with text `Chat`
- `frontend/src/modules/knowledge/KnowledgeView.vue` with text `Knowledge`
- `frontend/src/modules/runs/RunsView.vue` with text `Runs`
- `frontend/src/modules/settings/SettingsView.vue` with text `Settings`

- [ ] **Step 5: Install dependencies**

Run:

```bash
cd frontend
npm install
```

Expected: `package-lock.json` is created and dependencies install successfully.

- [ ] **Step 6: Verify scaffold**

Run:

```bash
cd frontend
npm run typecheck
npm run test
npm run build
```

Expected: all commands PASS. `npm run build` writes `src/main/resources/static/index.html` and bundled assets.

- [ ] **Step 7: Commit frontend scaffold**

```bash
git add frontend package-lock.json src/main/resources/static
git commit -m "feat: 初始化 Vue 工作台前端"
```

If `package-lock.json` is under `frontend/`, use:

```bash
git add frontend src/main/resources/static
git commit -m "feat: 初始化 Vue 工作台前端"
```

---

### Task 7: Frontend API Client, Types, SSE Parser, and Stores

**Files:**
- Create: `frontend/src/shared/api/types.ts`
- Create: `frontend/src/shared/api/client.ts`
- Create: `frontend/src/shared/api/chatStream.ts`
- Create: `frontend/src/shared/stores/documents.ts`
- Create: `frontend/src/shared/stores/chat.ts`
- Create: `frontend/src/shared/stores/runtime.ts`
- Test: `frontend/src/shared/api/client.test.ts`
- Test: `frontend/src/shared/api/chatStream.test.ts`

- [ ] **Step 1: Add shared API types**

Create `frontend/src/shared/api/types.ts`:

```ts
export type DocumentStatus = 'PENDING' | 'INDEXING' | 'READY' | 'FAILED'

export type Citation = {
  documentId: string
  filename: string
  chunkId: string
  snippet: string
  score: number
}

export type DocumentItem = {
  id: string
  filename: string
  contentType: string
  fileSize: number
  status: DocumentStatus
  errorMessage: string | null
  createdAt: string
  updatedAt: string
}

export type DocumentChunk = {
  id: string
  documentId: string
  chunkIndex: number
  content: string
  tokenCount: number
  metadata: Record<string, unknown>
  createdAt: string
}

export type DocumentDetail = {
  document: DocumentItem
  chunks: DocumentChunk[]
}

export type Conversation = {
  id: string
  title: string
  createdAt: string
  updatedAt: string
}

export type ChatMessage = {
  id: string
  conversationId: string
  role: 'USER' | 'ASSISTANT' | 'SYSTEM'
  content: string
  citations: Citation[]
  createdAt: string
}

export type ConversationDetail = {
  conversation: Conversation
  messages: ChatMessage[]
}

export type RuntimeStatus = {
  status: string
  components: Record<string, string>
  checkedAt: string
}

export type RuntimeSettings = {
  chunkSize: number
  chunkOverlap: number
  topK: number
  historyWindow: number
  embeddingDimensions: number
}

export type ApiErrorPayload = {
  code: string
  message: string
  timestamp: string
}
```

- [ ] **Step 2: Add failing API client test**

Create `frontend/src/shared/api/client.test.ts`:

```ts
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, requestJson } from './client'

describe('requestJson', () => {
  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('returns parsed json for ok responses', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({ ok: true }), { status: 200 })))

    await expect(requestJson('/api/test')).resolves.toEqual({ ok: true })
  })

  it('throws normalized ApiError for error payloads', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(
      JSON.stringify({ code: 'INVALID_REQUEST', message: 'bad request', timestamp: '2026-05-05T00:00:00Z' }),
      { status: 400, headers: { 'Content-Type': 'application/json' } }
    )))

    await expect(requestJson('/api/test')).rejects.toMatchObject({
      name: 'ApiError',
      code: 'INVALID_REQUEST',
      message: 'bad request',
      status: 400
    } satisfies Partial<ApiError>)
  })
})
```

- [ ] **Step 3: Implement API client**

Create `frontend/src/shared/api/client.ts`:

```ts
import type {
  ApiErrorPayload,
  Conversation,
  ConversationDetail,
  DocumentDetail,
  DocumentItem,
  RuntimeSettings,
  RuntimeStatus
} from './types'

export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly timestamp?: string

  constructor(status: number, payload: ApiErrorPayload) {
    super(payload.message)
    this.name = 'ApiError'
    this.status = status
    this.code = payload.code
    this.timestamp = payload.timestamp
  }
}

export async function requestJson<T>(url: string, init?: RequestInit): Promise<T> {
  const response = await fetch(url, init)
  if (!response.ok) {
    throw await parseError(response)
  }
  if (response.status === 204) {
    return undefined as T
  }
  return response.json() as Promise<T>
}

async function parseError(response: Response): Promise<ApiError> {
  try {
    const payload = await response.json() as ApiErrorPayload
    return new ApiError(response.status, payload)
  } catch {
    return new ApiError(response.status, {
      code: 'REQUEST_FAILED',
      message: `Request failed: ${response.status}`,
      timestamp: new Date().toISOString()
    })
  }
}

export const documentsApi = {
  list: () => requestJson<DocumentItem[]>('/api/documents'),
  get: (id: string) => requestJson<DocumentDetail>(`/api/documents/${id}`),
  upload: (file: File) => {
    const formData = new FormData()
    formData.append('file', file)
    return requestJson<DocumentItem>('/api/documents', { method: 'POST', body: formData })
  },
  retry: (id: string) => requestJson<DocumentItem>(`/api/documents/${id}/retry`, { method: 'POST' }),
  delete: (id: string) => requestJson<void>(`/api/documents/${id}`, { method: 'DELETE' })
}

export const conversationsApi = {
  create: () => requestJson<Conversation>('/api/conversations', { method: 'POST' }),
  list: () => requestJson<Conversation[]>('/api/conversations'),
  get: (id: string) => requestJson<ConversationDetail>(`/api/conversations/${id}`),
  messages: (id: string) => requestJson<ConversationDetail['messages']>(`/api/conversations/${id}/messages`),
  answer: (id: string, message: string) => requestJson<{ content: string; citations: unknown[] }>(
    `/api/conversations/${id}/messages`,
    {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ message })
    }
  ),
  delete: (id: string) => requestJson<void>(`/api/conversations/${id}`, { method: 'DELETE' })
}

export const runtimeApi = {
  status: () => requestJson<RuntimeStatus>('/api/runtime/status'),
  settings: () => requestJson<RuntimeSettings>('/api/runtime/settings')
}
```

- [ ] **Step 4: Add SSE parser test**

Create `frontend/src/shared/api/chatStream.test.ts`:

```ts
import { describe, expect, it } from 'vitest'
import { parseSseFrame } from './chatStream'

describe('parseSseFrame', () => {
  it('parses named json events', () => {
    const event = parseSseFrame('event: token\\ndata: {"content":"hello"}\\n\\n')

    expect(event).toEqual({ type: 'token', data: { content: 'hello' } })
  })
})
```

- [ ] **Step 5: Implement SSE parser and stream function**

Create `frontend/src/shared/api/chatStream.ts`:

```ts
import type { Citation } from './types'

export type ChatStreamEvent =
  | { type: 'retrieval_started'; data: Record<string, never> }
  | { type: 'retrieval_completed'; data: { citations: Citation[] } }
  | { type: 'token'; data: { content: string } }
  | { type: 'completed'; data: { messageId: string; citations: Citation[] } }
  | { type: 'error'; data: { code: string; message: string } }

export function parseSseFrame(frame: string): ChatStreamEvent | null {
  const eventLine = frame.split('\n').find((line) => line.startsWith('event:'))
  const dataLine = frame.split('\n').find((line) => line.startsWith('data:'))
  if (!eventLine || !dataLine) return null

  const type = eventLine.slice('event:'.length).trim() as ChatStreamEvent['type']
  const rawData = dataLine.slice('data:'.length).trim()
  const data = rawData ? JSON.parse(rawData) : {}
  return { type, data } as ChatStreamEvent
}

export async function streamChat(
  conversationId: string,
  message: string,
  handlers: {
    signal?: AbortSignal
    onEvent: (event: ChatStreamEvent) => void
  }
) {
  const response = await fetch(`/api/conversations/${conversationId}/stream`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ message }),
    signal: handlers.signal
  })
  if (!response.ok || !response.body) {
    throw new Error(`Stream failed: ${response.status}`)
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''

  while (true) {
    const { value, done } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    const frames = buffer.split('\n\n')
    buffer = frames.pop() ?? ''
    for (const frame of frames) {
      const event = parseSseFrame(frame)
      if (event) handlers.onEvent(event)
    }
  }
}
```

- [ ] **Step 6: Add stores**

Create `frontend/src/shared/stores/documents.ts`:

```ts
import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { documentsApi } from '@/shared/api/client'
import type { DocumentDetail, DocumentItem } from '@/shared/api/types'

export const useDocumentsStore = defineStore('documents', () => {
  const items = ref<DocumentItem[]>([])
  const selected = ref<DocumentDetail | null>(null)
  const loading = ref(false)

  const readyDocuments = computed(() => items.value.filter((item) => item.status === 'READY'))

  async function load() {
    loading.value = true
    try {
      items.value = await documentsApi.list()
    } finally {
      loading.value = false
    }
  }

  async function upload(file: File) {
    const document = await documentsApi.upload(file)
    items.value = [document, ...items.value.filter((item) => item.id !== document.id)]
    return document
  }

  async function loadDetail(id: string) {
    selected.value = await documentsApi.get(id)
    return selected.value
  }

  async function retry(id: string) {
    const document = await documentsApi.retry(id)
    items.value = items.value.map((item) => item.id === id ? document : item)
  }

  async function remove(id: string) {
    await documentsApi.delete(id)
    items.value = items.value.filter((item) => item.id !== id)
    if (selected.value?.document.id === id) selected.value = null
  }

  return { items, selected, loading, readyDocuments, load, upload, loadDetail, retry, remove }
})
```

Create `frontend/src/shared/stores/chat.ts`:

```ts
import { defineStore } from 'pinia'
import { ref } from 'vue'
import { conversationsApi } from '@/shared/api/client'
import { streamChat } from '@/shared/api/chatStream'
import type { ChatMessage, Citation, Conversation } from '@/shared/api/types'

export type ChatStatus = 'idle' | 'creating_conversation' | 'retrieving' | 'streaming' | 'completed' | 'failed' | 'cancelled'

export const useChatStore = defineStore('chat', () => {
  const conversations = ref<Conversation[]>([])
  const currentConversation = ref<Conversation | null>(null)
  const messages = ref<ChatMessage[]>([])
  const citations = ref<Citation[]>([])
  const status = ref<ChatStatus>('idle')
  const controller = ref<AbortController | null>(null)

  async function ensureConversation() {
    if (currentConversation.value) return currentConversation.value
    status.value = 'creating_conversation'
    currentConversation.value = await conversationsApi.create()
    return currentConversation.value
  }

  async function send(message: string) {
    const conversation = await ensureConversation()
    const userMessage: ChatMessage = {
      id: crypto.randomUUID(),
      conversationId: conversation.id,
      role: 'USER',
      content: message,
      citations: [],
      createdAt: new Date().toISOString()
    }
    const assistantMessage: ChatMessage = {
      id: crypto.randomUUID(),
      conversationId: conversation.id,
      role: 'ASSISTANT',
      content: '',
      citations: [],
      createdAt: new Date().toISOString()
    }
    messages.value.push(userMessage, assistantMessage)
    controller.value = new AbortController()

    try {
      await streamChat(conversation.id, message, {
        signal: controller.value.signal,
        onEvent(event) {
          if (event.type === 'retrieval_started') status.value = 'retrieving'
          if (event.type === 'retrieval_completed') citations.value = event.data.citations
          if (event.type === 'token') {
            status.value = 'streaming'
            assistantMessage.content += event.data.content
          }
          if (event.type === 'completed') {
            assistantMessage.id = event.data.messageId
            assistantMessage.citations = event.data.citations
            citations.value = event.data.citations
            status.value = 'completed'
          }
          if (event.type === 'error') status.value = 'failed'
        }
      })
    } catch (error) {
      status.value = controller.value.signal.aborted ? 'cancelled' : 'failed'
      throw error
    } finally {
      controller.value = null
    }
  }

  function stop() {
    controller.value?.abort()
    status.value = 'cancelled'
  }

  return { conversations, currentConversation, messages, citations, status, ensureConversation, send, stop }
})
```

Create `frontend/src/shared/stores/runtime.ts`:

```ts
import { defineStore } from 'pinia'
import { ref } from 'vue'
import { runtimeApi } from '@/shared/api/client'
import type { RuntimeSettings, RuntimeStatus } from '@/shared/api/types'

export const useRuntimeStore = defineStore('runtime', () => {
  const status = ref<RuntimeStatus | null>(null)
  const settings = ref<RuntimeSettings | null>(null)

  async function load() {
    const [nextStatus, nextSettings] = await Promise.all([
      runtimeApi.status(),
      runtimeApi.settings()
    ])
    status.value = nextStatus
    settings.value = nextSettings
  }

  return { status, settings, load }
})
```

- [ ] **Step 7: Run frontend API tests**

Run:

```bash
cd frontend
npm run test
npm run typecheck
```

Expected: PASS.

- [ ] **Step 8: Commit frontend API layer**

```bash
git add frontend/src/shared
git commit -m "feat: 添加前端 API 和状态层"
```

---

### Task 8: Workbench Layout and Routes

**Files:**
- Modify: `frontend/src/app/router.ts`
- Create/Modify: `frontend/src/layouts/WorkbenchLayout.vue`
- Modify: `frontend/src/modules/chat/ChatView.vue`
- Modify: `frontend/src/modules/knowledge/KnowledgeView.vue`
- Modify: `frontend/src/modules/runs/RunsView.vue`
- Modify: `frontend/src/modules/settings/SettingsView.vue`
- Test: `frontend/src/layouts/WorkbenchLayout.test.ts`

- [ ] **Step 1: Add layout component test**

Create `frontend/src/layouts/WorkbenchLayout.test.ts`:

```ts
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import WorkbenchLayout from './WorkbenchLayout.vue'

describe('WorkbenchLayout', () => {
  it('renders global navigation and slots', () => {
    const wrapper = mount(WorkbenchLayout, {
      global: {
        stubs: ['router-link']
      },
      slots: {
        context: '<div data-test="context">Context</div>',
        default: '<div data-test="main">Main</div>'
      }
    })

    expect(wrapper.text()).toContain('AgentLab')
    expect(wrapper.text()).toContain('Chat')
    expect(wrapper.find('[data-test="context"]').exists()).toBe(true)
    expect(wrapper.find('[data-test="main"]').exists()).toBe(true)
  })
})
```

- [ ] **Step 2: Implement WorkbenchLayout**

Create `frontend/src/layouts/WorkbenchLayout.vue`:

```vue
<template>
  <div class="workbench">
    <aside class="global-nav">
      <div class="brand">A</div>
      <nav class="nav-items">
        <router-link v-for="item in navItems" :key="item.to" :to="item.to" class="nav-item">
          <component :is="item.icon" />
          <span>{{ item.label }}</span>
        </router-link>
      </nav>
    </aside>

    <aside class="context-panel">
      <slot name="context" />
    </aside>

    <main class="main-panel">
      <slot />
    </main>
  </div>
</template>

<script setup lang="ts">
import { IconBook, IconMessage, IconSettings, IconThunderbolt } from '@arco-design/web-vue/es/icon'

const navItems = [
  { to: '/chat', label: 'Chat', icon: IconMessage },
  { to: '/knowledge', label: 'Knowledge', icon: IconBook },
  { to: '/runs', label: 'Runs', icon: IconThunderbolt },
  { to: '/settings', label: 'Settings', icon: IconSettings }
]
</script>

<style scoped>
.workbench {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 76px minmax(280px, 340px) minmax(0, 1fr);
  background: var(--agent-bg);
}

.global-nav {
  background: var(--agent-sidebar);
  color: #d0d5dd;
  padding: 14px 10px;
  display: grid;
  grid-template-rows: auto 1fr;
  gap: 18px;
}

.brand {
  height: 40px;
  border-radius: 10px;
  background: var(--agent-accent);
  color: white;
  display: grid;
  place-items: center;
  font-weight: 800;
}

.nav-items {
  display: grid;
  align-content: start;
  gap: 10px;
}

.nav-item {
  color: inherit;
  text-decoration: none;
  border-radius: 10px;
  padding: 8px 4px;
  display: grid;
  gap: 4px;
  justify-items: center;
  font-size: 11px;
}

.nav-item.router-link-active {
  background: #1d2939;
  color: white;
}

.context-panel {
  min-width: 0;
  border-right: 1px solid var(--agent-line);
  background: var(--agent-panel);
}

.main-panel {
  min-width: 0;
  min-height: 100vh;
}

@media (max-width: 920px) {
  .workbench {
    grid-template-columns: 64px minmax(0, 1fr);
  }

  .context-panel {
    display: none;
  }
}
</style>
```

- [ ] **Step 3: Wrap route views in layout**

Update `ChatView.vue`:

```vue
<template>
  <WorkbenchLayout>
    <template #context>
      <div class="panel-pad">
        <h2>知识库</h2>
        <p>上传文档后即可用于 RAG 检索。</p>
      </div>
    </template>
    <div class="panel-pad">
      <h1>RAG Chat</h1>
    </div>
  </WorkbenchLayout>
</template>

<script setup lang="ts">
import WorkbenchLayout from '@/layouts/WorkbenchLayout.vue'
</script>

<style scoped>
.panel-pad {
  padding: 20px;
}
</style>
```

Use the same `WorkbenchLayout` wrapper in `KnowledgeView.vue`, `RunsView.vue`, and `SettingsView.vue` with route-specific headings.

- [ ] **Step 4: Run layout tests and build**

Run:

```bash
cd frontend
npm run test
npm run build
```

Expected: PASS.

- [ ] **Step 5: Commit layout**

```bash
git add frontend/src/app/router.ts frontend/src/layouts frontend/src/modules
git commit -m "feat: 添加三栏工作台布局"
```

---

### Task 9: Chat and Knowledge UI Modules

**Files:**
- Modify: `frontend/src/modules/chat/ChatView.vue`
- Create: `frontend/src/modules/chat/components/ChatComposer.vue`
- Create: `frontend/src/modules/chat/components/MessageList.vue`
- Create: `frontend/src/modules/chat/components/CitationPanel.vue`
- Modify: `frontend/src/modules/knowledge/KnowledgeView.vue`
- Create: `frontend/src/modules/knowledge/components/DocumentList.vue`
- Create: `frontend/src/modules/knowledge/components/DocumentDetail.vue`
- Test: `frontend/src/modules/chat/components/ChatComposer.test.ts`

- [ ] **Step 1: Add ChatComposer test**

Create `frontend/src/modules/chat/components/ChatComposer.test.ts`:

```ts
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import ChatComposer from './ChatComposer.vue'

describe('ChatComposer', () => {
  it('emits submit with trimmed text', async () => {
    const wrapper = mount(ChatComposer, { props: { disabled: false, streaming: false } })

    await wrapper.find('textarea').setValue('  hello  ')
    await wrapper.find('form').trigger('submit.prevent')

    expect(wrapper.emitted('submit')?.[0]).toEqual(['hello'])
  })

  it('emits stop while streaming', async () => {
    const wrapper = mount(ChatComposer, { props: { disabled: false, streaming: true } })

    await wrapper.find('button').trigger('click')

    expect(wrapper.emitted('stop')).toHaveLength(1)
  })
})
```

- [ ] **Step 2: Implement ChatComposer**

Create `ChatComposer.vue`:

```vue
<template>
  <form class="composer" @submit.prevent="handleSubmit">
    <a-textarea
      v-model="text"
      placeholder="输入问题，基于当前知识库提问..."
      :disabled="disabled"
      :auto-size="{ minRows: 2, maxRows: 6 }"
    />
    <a-button v-if="streaming" status="danger" @click="$emit('stop')">停止</a-button>
    <a-button v-else type="primary" html-type="submit" :disabled="disabled || !text.trim()">发送</a-button>
  </form>
</template>

<script setup lang="ts">
import { ref } from 'vue'

defineProps<{ disabled: boolean; streaming: boolean }>()
const emit = defineEmits<{ submit: [message: string]; stop: [] }>()
const text = ref('')

function handleSubmit() {
  const value = text.value.trim()
  if (!value) return
  emit('submit', value)
  text.value = ''
}
</script>

<style scoped>
.composer {
  border-top: 1px solid var(--agent-line);
  padding: 14px 18px;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 12px;
  background: white;
}
</style>
```

- [ ] **Step 3: Implement message and citation components**

Create `MessageList.vue`:

```vue
<template>
  <div class="messages">
    <article v-for="message in messages" :key="message.id" class="message" :class="message.role.toLowerCase()">
      <div class="role">{{ message.role }}</div>
      <div class="content">{{ message.content || '...' }}</div>
    </article>
  </div>
</template>

<script setup lang="ts">
import type { ChatMessage } from '@/shared/api/types'

defineProps<{ messages: ChatMessage[] }>()
</script>

<style scoped>
.messages {
  min-height: 0;
  overflow: auto;
  padding: 22px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.message {
  max-width: min(760px, 84%);
  border: 1px solid var(--agent-line);
  border-radius: 12px;
  padding: 12px 14px;
  background: white;
}

.message.user {
  align-self: flex-end;
  background: #eef4ff;
  border-color: #b9cdfd;
}

.role {
  color: var(--agent-muted);
  font-size: 12px;
  font-weight: 760;
  margin-bottom: 6px;
}

.content {
  line-height: 1.6;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
</style>
```

Create `CitationPanel.vue`:

```vue
<template>
  <aside class="citations">
    <h3>引用来源</h3>
    <a-empty v-if="citations.length === 0" description="暂无引用" />
    <a-list v-else :bordered="false">
      <a-list-item v-for="citation in citations" :key="citation.chunkId">
        <a-list-item-meta :title="citation.filename" :description="citation.snippet" />
        <template #actions>
          <a-tag>{{ citation.score.toFixed(2) }}</a-tag>
        </template>
      </a-list-item>
    </a-list>
  </aside>
</template>

<script setup lang="ts">
import type { Citation } from '@/shared/api/types'

defineProps<{ citations: Citation[] }>()
</script>

<style scoped>
.citations {
  border-left: 1px solid var(--agent-line);
  background: white;
  padding: 18px;
  min-width: 280px;
  overflow: auto;
}
</style>
```

- [ ] **Step 4: Implement ChatView integration**

Replace `ChatView.vue`:

```vue
<template>
  <WorkbenchLayout>
    <template #context>
      <DocumentList
        :documents="documents.items"
        :loading="documents.loading"
        @refresh="documents.load"
        @upload="documents.upload"
        @retry="documents.retry"
      />
    </template>

    <section class="chat-shell">
      <header class="chat-header">
        <div>
          <h1>RAG Chat</h1>
          <p>基于当前知识库进行流式问答。</p>
        </div>
        <a-tag>{{ chat.status }}</a-tag>
      </header>
      <div class="chat-body">
        <MessageList :messages="chat.messages" />
        <CitationPanel :citations="chat.citations" />
      </div>
      <ChatComposer
        :disabled="chat.status === 'creating_conversation'"
        :streaming="chat.status === 'retrieving' || chat.status === 'streaming'"
        @submit="chat.send"
        @stop="chat.stop"
      />
    </section>
  </WorkbenchLayout>
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import WorkbenchLayout from '@/layouts/WorkbenchLayout.vue'
import { useChatStore } from '@/shared/stores/chat'
import { useDocumentsStore } from '@/shared/stores/documents'
import ChatComposer from './components/ChatComposer.vue'
import CitationPanel from './components/CitationPanel.vue'
import MessageList from './components/MessageList.vue'
import DocumentList from '@/modules/knowledge/components/DocumentList.vue'

const chat = useChatStore()
const documents = useDocumentsStore()

onMounted(() => {
  void documents.load()
})
</script>

<style scoped>
.chat-shell {
  min-height: 100vh;
  display: grid;
  grid-template-rows: auto minmax(0, 1fr) auto;
}

.chat-header {
  height: 72px;
  padding: 16px 22px;
  background: rgba(255, 255, 255, 0.92);
  border-bottom: 1px solid var(--agent-line);
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.chat-header h1 {
  margin: 0;
  font-size: 20px;
}

.chat-header p {
  margin: 4px 0 0;
  color: var(--agent-muted);
}

.chat-body {
  min-height: 0;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
}
</style>
```

- [ ] **Step 5: Implement document list and detail**

Create `DocumentList.vue`:

```vue
<template>
  <section class="document-list">
    <header>
      <div>
        <h2>知识库</h2>
        <p>{{ documents.length }} documents</p>
      </div>
      <a-upload :show-file-list="false" :custom-request="upload">
        <template #upload-button>
          <a-button type="primary">上传</a-button>
        </template>
      </a-upload>
    </header>

    <a-spin :loading="loading">
      <a-list :bordered="false">
        <a-list-item v-for="document in documents" :key="document.id">
          <a-list-item-meta :title="document.filename" :description="`${document.fileSize} bytes`" />
          <template #actions>
            <a-tag :color="statusColor(document.status)">{{ document.status }}</a-tag>
            <a-button v-if="document.status === 'FAILED'" size="mini" @click="$emit('retry', document.id)">重试</a-button>
          </template>
        </a-list-item>
      </a-list>
    </a-spin>
  </section>
</template>

<script setup lang="ts">
import type { RequestOption } from '@arco-design/web-vue'
import type { DocumentItem, DocumentStatus } from '@/shared/api/types'

defineProps<{ documents: DocumentItem[]; loading: boolean }>()
const emit = defineEmits<{ refresh: []; upload: [file: File]; retry: [id: string] }>()

function upload(option: RequestOption) {
  emit('upload', option.fileItem.file as File)
  option.onSuccess?.({})
}

function statusColor(status: DocumentStatus) {
  if (status === 'READY') return 'green'
  if (status === 'FAILED') return 'red'
  return 'blue'
}
</script>

<style scoped>
.document-list {
  padding: 18px;
}

header {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

h2 {
  margin: 0;
}

p {
  margin: 4px 0 0;
  color: var(--agent-muted);
}
</style>
```

Create `DocumentDetail.vue`:

```vue
<template>
  <section class="document-detail">
    <a-empty v-if="!detail" description="选择一个文档查看详情" />
    <template v-else>
      <header>
        <h1>{{ detail.document.filename }}</h1>
        <a-tag>{{ detail.document.status }}</a-tag>
      </header>
      <a-descriptions :column="2" bordered>
        <a-descriptions-item label="Content Type">{{ detail.document.contentType }}</a-descriptions-item>
        <a-descriptions-item label="File Size">{{ detail.document.fileSize }}</a-descriptions-item>
        <a-descriptions-item label="Created">{{ detail.document.createdAt }}</a-descriptions-item>
        <a-descriptions-item label="Updated">{{ detail.document.updatedAt }}</a-descriptions-item>
      </a-descriptions>
      <a-list class="chunks" :bordered="false">
        <a-list-item v-for="chunk in detail.chunks" :key="chunk.id">
          <a-list-item-meta :title="`Chunk ${chunk.chunkIndex}`" :description="chunk.content" />
        </a-list-item>
      </a-list>
    </template>
  </section>
</template>

<script setup lang="ts">
import type { DocumentDetail } from '@/shared/api/types'

defineProps<{ detail: DocumentDetail | null }>()
</script>

<style scoped>
.document-detail {
  padding: 22px;
}

header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
}

.chunks {
  margin-top: 18px;
}
</style>
```

- [ ] **Step 6: Implement KnowledgeView**

Replace `KnowledgeView.vue`:

```vue
<template>
  <WorkbenchLayout>
    <template #context>
      <DocumentList
        :documents="documents.items"
        :loading="documents.loading"
        @refresh="documents.load"
        @upload="documents.upload"
        @retry="documents.retry"
      />
    </template>
    <DocumentDetail :detail="documents.selected" />
  </WorkbenchLayout>
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import WorkbenchLayout from '@/layouts/WorkbenchLayout.vue'
import { useDocumentsStore } from '@/shared/stores/documents'
import DocumentDetail from './components/DocumentDetail.vue'
import DocumentList from './components/DocumentList.vue'

const documents = useDocumentsStore()

onMounted(() => {
  void documents.load()
})
</script>
```

- [ ] **Step 7: Run module tests and build**

Run:

```bash
cd frontend
npm run test
npm run build
```

Expected: PASS.

- [ ] **Step 8: Commit chat and knowledge UI**

```bash
git add frontend/src/modules frontend/src/shared/stores
git commit -m "feat: 实现聊天和知识库工作台"
```

---

### Task 10: Runtime and Settings UI Modules

**Files:**
- Modify: `frontend/src/modules/runs/RunsView.vue`
- Modify: `frontend/src/modules/settings/SettingsView.vue`

- [ ] **Step 1: Implement RunsView**

Replace `RunsView.vue`:

```vue
<template>
  <WorkbenchLayout>
    <template #context>
      <div class="context">
        <h2>运行状态</h2>
        <p>健康检查和关键依赖状态。</p>
      </div>
    </template>
    <section class="page">
      <header>
        <h1>Runtime</h1>
        <a-button @click="runtime.load">刷新</a-button>
      </header>
      <a-card>
        <a-statistic title="Application" :value="runtime.status?.status ?? 'UNKNOWN'" />
      </a-card>
      <a-card title="Components">
        <a-list :bordered="false">
          <a-list-item v-for="(value, key) in runtime.status?.components ?? {}" :key="key">
            <a-list-item-meta :title="key" :description="value" />
          </a-list-item>
        </a-list>
      </a-card>
    </section>
  </WorkbenchLayout>
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import WorkbenchLayout from '@/layouts/WorkbenchLayout.vue'
import { useRuntimeStore } from '@/shared/stores/runtime'

const runtime = useRuntimeStore()

onMounted(() => {
  void runtime.load()
})
</script>

<style scoped>
.context,
.page {
  padding: 22px;
}

header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
}

.page {
  display: grid;
  gap: 16px;
}
</style>
```

- [ ] **Step 2: Implement SettingsView**

Replace `SettingsView.vue`:

```vue
<template>
  <WorkbenchLayout>
    <template #context>
      <div class="context">
        <h2>配置</h2>
        <p>只显示非敏感运行配置。</p>
      </div>
    </template>
    <section class="page">
      <h1>Settings</h1>
      <a-descriptions v-if="runtime.settings" bordered :column="2">
        <a-descriptions-item label="Chunk Size">{{ runtime.settings.chunkSize }}</a-descriptions-item>
        <a-descriptions-item label="Chunk Overlap">{{ runtime.settings.chunkOverlap }}</a-descriptions-item>
        <a-descriptions-item label="Top K">{{ runtime.settings.topK }}</a-descriptions-item>
        <a-descriptions-item label="History Window">{{ runtime.settings.historyWindow }}</a-descriptions-item>
        <a-descriptions-item label="Embedding Dimensions">{{ runtime.settings.embeddingDimensions }}</a-descriptions-item>
      </a-descriptions>
      <a-empty v-else description="配置未加载" />
    </section>
  </WorkbenchLayout>
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import WorkbenchLayout from '@/layouts/WorkbenchLayout.vue'
import { useRuntimeStore } from '@/shared/stores/runtime'

const runtime = useRuntimeStore()

onMounted(() => {
  void runtime.load()
})
</script>

<style scoped>
.context,
.page {
  padding: 22px;
}
</style>
```

- [ ] **Step 3: Verify frontend**

Run:

```bash
cd frontend
npm run typecheck
npm run test
npm run build
```

Expected: PASS.

- [ ] **Step 4: Commit runtime/settings UI**

```bash
git add frontend/src/modules/runs frontend/src/modules/settings
git commit -m "feat: 添加运行状态和配置页面"
```

---

### Task 11: Full Verification and Integration Cleanup

**Files:**
- Read: `README.md`
- Read: `AGENTS.md`
- Test: `src/test/java/com/yy/agentlab/AgentLabApplicationTests.java`

- [ ] **Step 1: Run backend tests**

Run:

```bash
mvn test
```

Expected: PASS. If Testcontainers fails because Docker is unavailable, run:

```bash
mvn -q -Dtest='!*JdbcRepositoryTest' test
```

Expected: non-container tests PASS, and note Docker as the only blocked verification.

- [ ] **Step 2: Run frontend checks**

Run:

```bash
cd frontend
npm run typecheck
npm run test
npm run build
```

Expected: PASS.

- [ ] **Step 3: Verify Spring Boot serves built SPA**

Run:

```bash
mvn -q -DskipTests spring-boot:run
```

Expected: app starts on `http://localhost:8080`.

In another shell, verify:

```bash
curl -I http://localhost:8080/chat
curl -I http://localhost:8080/knowledge
curl -s http://localhost:8080/api/runtime/settings
```

Expected:

```text
HTTP/1.1 200
HTTP/1.1 200
JSON with chunkSize/topK/historyWindow
```

- [ ] **Step 4: Verify Vite dev proxy**

Run:

```bash
cd frontend
npm run dev
```

Expected: Vite starts on `http://127.0.0.1:5173`.

Open `http://127.0.0.1:5173/chat` and verify document list loads from `/api/documents` through the proxy.

- [ ] **Step 5: Check git status**

Run:

```bash
git status --short
```

Expected: only intentional source changes remain. Do not include `.superpowers/` visual brainstorming files in commits.

- [ ] **Step 6: Final commit if integration fixes were needed**

If Step 1-5 produced cleanup changes, stage only those exact files from `git status --short`:

```bash
git add path/to/changed-file
git commit -m "fix: 完成 Vue 工作台集成验证"
```

If no cleanup changes were needed, do not create an empty commit.
