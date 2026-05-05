package com.yy.agentlab.infrastructure.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yy.agentlab.domain.document.DocumentChunk;
import com.yy.agentlab.domain.document.DocumentStatus;
import com.yy.agentlab.domain.document.KnowledgeDocument;
import com.yy.agentlab.infrastructure.vector.VectorSql;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcDocumentRepository {

    private static final RowMapper<KnowledgeDocument> DOCUMENT_ROW_MAPPER = JdbcDocumentRepository::mapDocument;
    private static final TypeReference<Map<String, Object>> METADATA_TYPE = new TypeReference<>() {
    };

    private final JdbcClient jdbcClient;
    private final ObjectMapper objectMapper;
    private final RowMapper<DocumentChunk> chunkRowMapper = this::mapChunk;

    public JdbcDocumentRepository(JdbcClient jdbcClient, ObjectMapper objectMapper) {
        this.jdbcClient = jdbcClient;
        this.objectMapper = objectMapper;
    }

    public KnowledgeDocument create(String filename, String contentType, long fileSize, String storagePath) {
        // 入库前拦截无效文档元数据，避免依赖数据库或领域映射事后失败。
        requireText(filename, "filename");
        requireText(contentType, "contentType");
        requireText(storagePath, "storagePath");
        if (fileSize < 0) {
            throw new IllegalArgumentException("fileSize must be greater than or equal to 0");
        }

        // 新上传的文档先进入 PENDING，后续由解析/索引流程推进到 READY 或 FAILED。
        return jdbcClient.sql("""
                        INSERT INTO knowledge_document (filename, content_type, file_size, storage_path, status)
                        VALUES (:filename, :contentType, :fileSize, :storagePath, :status)
                        RETURNING *
                        """)
                .param("filename", filename)
                .param("contentType", contentType)
                .param("fileSize", fileSize)
                .param("storagePath", storagePath)
                .param("status", DocumentStatus.PENDING.name())
                .query(DOCUMENT_ROW_MAPPER)
                .single();
    }

    public void updateStatus(UUID id, DocumentStatus status, String errorMessage) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(status, "status");

        // 状态变化代表异步处理进度推进，需要同步刷新 updated_at 供列表排序和排障使用。
        jdbcClient.sql("""
                        UPDATE knowledge_document
                        SET status = :status, error_message = :errorMessage, updated_at = now()
                        WHERE id = :id
                        """)
                .param("id", id)
                .param("status", status.name())
                .param("errorMessage", errorMessage)
                .update();
    }

    public void insertChunk(UUID documentId, int chunkIndex, String content, int tokenCount,
                            Map<String, Object> metadata, float[] embedding) {
        // 写入前做领域侧校验，避免无效 chunk 进入 JSON/vector 序列化或数据库约束阶段。
        Objects.requireNonNull(documentId, "documentId");
        if (chunkIndex < 0) {
            throw new IllegalArgumentException("chunkIndex must be greater than or equal to 0");
        }
        requireText(content, "content");
        if (tokenCount < 0) {
            throw new IllegalArgumentException("tokenCount must be greater than or equal to 0");
        }
        requireEmbedding(embedding);

        String metadataJson = toJson(metadata == null ? Map.of() : metadata);
        String embeddingLiteral = VectorSql.toPgVectorLiteral(embedding);

        // 使用 CAST 避免 Spring named parameter 将 ::jsonb/::vector 误解析成参数名。
        jdbcClient.sql("""
                        INSERT INTO document_chunk (document_id, chunk_index, content, token_count, metadata_json, embedding)
                        VALUES (:documentId, :chunkIndex, :content, :tokenCount,
                                CAST(:metadata AS jsonb), CAST(:embedding AS vector))
                        """)
                .param("documentId", documentId)
                .param("chunkIndex", chunkIndex)
                .param("content", content)
                .param("tokenCount", tokenCount)
                .param("metadata", metadataJson)
                .param("embedding", embeddingLiteral)
                .update();
    }

    public List<KnowledgeDocument> findAll() {
        // 文档列表默认展示最新上传记录，避免调用方重复实现展示层排序。
        return jdbcClient.sql("""
                        SELECT *
                        FROM knowledge_document
                        ORDER BY created_at DESC
                        """)
                .query(DOCUMENT_ROW_MAPPER)
                .list();
    }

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
                .query(chunkRowMapper)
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

    private static KnowledgeDocument mapDocument(ResultSet rs, int rowNum) throws SQLException {
        return new KnowledgeDocument(
                rs.getObject("id", UUID.class),
                rs.getString("filename"),
                rs.getString("content_type"),
                rs.getLong("file_size"),
                rs.getString("storage_path"),
                DocumentStatus.valueOf(rs.getString("status")),
                rs.getString("error_message"),
                instant(rs, "created_at"),
                instant(rs, "updated_at")
        );
    }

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

    // PostgreSQL timestamptz 以 OffsetDateTime 读取，再收敛成领域模型统一使用的 Instant。
    private static java.time.Instant instant(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, OffsetDateTime.class).toInstant();
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    private static void requireEmbedding(float[] embedding) {
        Objects.requireNonNull(embedding, "embedding");
        if (embedding.length == 0) {
            throw new IllegalArgumentException("embedding must not be empty");
        }
    }

    private String toJson(Map<String, Object> metadata) {
        try {
            return objectMapper.writeValueAsString(metadata);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize chunk metadata", ex);
        }
    }

    private Map<String, Object> readJson(String json) {
        try {
            return objectMapper.readValue(json, METADATA_TYPE);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialize chunk metadata_json from JSONB", ex);
        }
    }
}
