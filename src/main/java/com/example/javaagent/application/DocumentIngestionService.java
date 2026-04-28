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
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Service
public class DocumentIngestionService {

    private final JdbcDocumentRepository repository;
    private final LocalFileStorage localFileStorage;
    private final DocumentParser documentParser;
    private final EmbeddingPort embeddingPort;
    private final AppProperties properties;
    private final MeterRegistry meterRegistry;

    public DocumentIngestionService(JdbcDocumentRepository repository, LocalFileStorage localFileStorage,
                                    DocumentParser documentParser, EmbeddingPort embeddingPort,
                                    AppProperties properties, MeterRegistry meterRegistry) {
        this.repository = repository;
        this.localFileStorage = localFileStorage;
        this.documentParser = documentParser;
        this.embeddingPort = embeddingPort;
        this.properties = properties;
        this.meterRegistry = meterRegistry;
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
            // 只在 READY 已写入后计为一次真正成功的 ingest。
            meterRegistry.counter("java_agent.document.ingest.success").increment();
            return readyDocument(document);
        } catch (RuntimeException ex) {
            // 失败计数覆盖 store/create 失败；只有建档成功后才有 document 可标记 FAILED。
            meterRegistry.counter("java_agent.document.ingest.failure").increment();
            if (document != null) {
                // 文档记录已创建后，失败状态只做 best-effort，保留原始业务失败作为主异常。
                markFailed(document, ex);
            }
            throw ex;
        } finally {
            sample.stop(meterRegistry.timer("java_agent.document.ingest"));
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
}
