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
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class DocumentIngestionService {

    private final JdbcDocumentRepository repository;
    private final LocalFileStorage localFileStorage;
    private final DocumentParser documentParser;
    private final EmbeddingPort embeddingPort;
    private final AppProperties properties;
    private final MeterRegistry meterRegistry;
    private final TransactionOperations transactionOperations;

    @Autowired
    public DocumentIngestionService(JdbcDocumentRepository repository, LocalFileStorage localFileStorage,
                                    DocumentParser documentParser, EmbeddingPort embeddingPort,
                                    AppProperties properties, MeterRegistry meterRegistry,
                                    PlatformTransactionManager transactionManager) {
        this(repository, localFileStorage, documentParser, embeddingPort, properties, meterRegistry,
                new TransactionTemplate(transactionManager));
    }

    DocumentIngestionService(JdbcDocumentRepository repository, LocalFileStorage localFileStorage,
                             DocumentParser documentParser, EmbeddingPort embeddingPort,
                             AppProperties properties, MeterRegistry meterRegistry,
                             TransactionOperations transactionOperations) {
        this.repository = repository;
        this.localFileStorage = localFileStorage;
        this.documentParser = documentParser;
        this.embeddingPort = embeddingPort;
        this.properties = properties;
        this.meterRegistry = meterRegistry;
        this.transactionOperations = transactionOperations;
    }

    public KnowledgeDocument ingest(MultipartFile multipartFile) {
        KnowledgeDocument document = null;
        Timer.Sample sample = Timer.start(meterRegistry);

        try {
            // 用一个 timer 覆盖文档从存储、建档到索引完成的核心入库路径，失败也会记录耗时。
            StoredFile storedFile = store(multipartFile);
            document = repository.create(
                    storedFile.originalFilename(),
                    storedFile.contentType(),
                    storedFile.size(),
                    storedFile.path().toString()
            );

            // 状态先从 PENDING 推进到 INDEXING，便于列表接口反映当前索引进度。
            repository.updateStatus(document.id(), DocumentStatus.INDEXING, null);

            List<PreparedChunk> preparedChunks = prepareIndex(document, storedFile);
            insertChunks(document, preparedChunks);
            repository.updateStatus(document.id(), DocumentStatus.READY, null);
            // 只在 READY 已写入后计为一次真正成功的 ingest。
            meterRegistry.counter("agent_lab.document.ingest.success").increment();
            return readyDocument(document);
        } catch (RuntimeException ex) {
            // 失败计数覆盖 store/create 失败；只有建档成功后才有 document 可标记 FAILED。
            meterRegistry.counter("agent_lab.document.ingest.failure").increment();
            if (document != null) {
                // 文档记录已创建后，失败状态只做 best-effort，保留原始业务失败作为主异常。
                markFailed(document, ex);
            }
            throw ex;
        } finally {
            sample.stop(meterRegistry.timer("agent_lab.document.ingest"));
        }
    }

    public KnowledgeDocument retry(UUID documentId) {
        KnowledgeDocument document = repository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found: " + documentId));
        if (document.status() != DocumentStatus.FAILED) {
            throw new IllegalStateException("Document is not failed: " + documentId);
        }
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            repository.updateStatus(document.id(), DocumentStatus.INDEXING, null);
            StoredFile storedFile = new StoredFile(
                    document.filename(),
                    document.contentType(),
                    document.fileSize(),
                    Path.of(document.storagePath())
            );
            List<PreparedChunk> preparedChunks = prepareIndex(document, storedFile);
            transactionOperations.executeWithoutResult(status -> replaceIndex(document, preparedChunks));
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

    private List<PreparedChunk> prepareIndex(KnowledgeDocument document, StoredFile storedFile) {
        ParsedDocument parsedDocument = documentParser.parse(storedFile);
        ChunkSplitter splitter = new ChunkSplitter(properties.rag().chunkSize(), properties.rag().chunkOverlap());
        List<String> chunks = splitter.split(parsedDocument.text());
        if (chunks.isEmpty()) {
            throw new IllegalStateException("No extractable text");
        }

        List<float[]> embeddings = embeddingPort.embedAll(chunks);
        // embedding 与 chunk 必须一一对应，否则会导致向量检索命中错误内容。
        if (embeddings.size() != chunks.size()) {
            throw new IllegalStateException("Embedding count does not match chunk count");
        }

        return java.util.stream.IntStream.range(0, chunks.size())
                .mapToObj(index -> {
                    String content = chunks.get(index);
                    return new PreparedChunk(
                            index,
                            content,
                            tokenCount(content),
                            Map.of("filename", document.filename(), "chunkIndex", index),
                            embeddings.get(index)
                    );
                })
                .toList();
    }

    private void replaceIndex(KnowledgeDocument document, List<PreparedChunk> preparedChunks) {
        repository.deleteChunks(document.id());
        insertChunks(document, preparedChunks);
        repository.updateStatus(document.id(), DocumentStatus.READY, null);
    }

    private void insertChunks(KnowledgeDocument document, List<PreparedChunk> preparedChunks) {
        for (PreparedChunk chunk : preparedChunks) {
            repository.insertChunk(
                    document.id(),
                    chunk.chunkIndex(),
                    chunk.content(),
                    chunk.tokenCount(),
                    chunk.metadata(),
                    chunk.embedding()
            );
        }
    }

    private StoredFile store(MultipartFile multipartFile) {
        try {
            return localFileStorage.store(multipartFile);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store uploaded file", ex);
        }
    }

    private static int tokenCount(String content) {
        if (content == null || content.isBlank()) {
            return 0;
        }
        return content.trim().split("\\s+").length;
    }

    private static KnowledgeDocument readyDocument(KnowledgeDocument document) {
        return new KnowledgeDocument(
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
    }

    private void markFailed(KnowledgeDocument document, RuntimeException originalFailure) {
        try {
            repository.updateStatus(document.id(), DocumentStatus.FAILED, originalFailure.getMessage());
        } catch (RuntimeException statusUpdateFailure) {
            originalFailure.addSuppressed(statusUpdateFailure);
        }
    }

    private record PreparedChunk(
            int chunkIndex,
            String content,
            int tokenCount,
            Map<String, Object> metadata,
            float[] embedding
    ) {
    }
}
