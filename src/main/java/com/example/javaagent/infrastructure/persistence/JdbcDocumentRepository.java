package com.example.javaagent.infrastructure.persistence;

import com.example.javaagent.domain.document.DocumentStatus;
import com.example.javaagent.domain.document.KnowledgeDocument;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Repository
public class JdbcDocumentRepository {

    private static final RowMapper<KnowledgeDocument> DOCUMENT_ROW_MAPPER = JdbcDocumentRepository::mapDocument;

    private final JdbcClient jdbcClient;

    public JdbcDocumentRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public KnowledgeDocument create(String filename, String contentType, long fileSize, String storagePath) {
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

    public List<KnowledgeDocument> findAll() {
        return jdbcClient.sql("""
                        SELECT *
                        FROM knowledge_document
                        ORDER BY created_at DESC
                        """)
                .query(DOCUMENT_ROW_MAPPER)
                .list();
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

    private static java.time.Instant instant(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, OffsetDateTime.class).toInstant();
    }
}
