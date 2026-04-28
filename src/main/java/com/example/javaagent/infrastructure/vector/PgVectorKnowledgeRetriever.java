package com.example.javaagent.infrastructure.vector;

import com.example.javaagent.domain.document.DocumentStatus;
import com.example.javaagent.domain.retrieval.RetrievalResult;
import com.example.javaagent.infrastructure.ai.EmbeddingPort;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Component
public class PgVectorKnowledgeRetriever implements KnowledgeRetriever {

    private static final RowMapper<RetrievalResult> RETRIEVAL_ROW_MAPPER = PgVectorKnowledgeRetriever::mapResult;

    private final JdbcClient jdbcClient;
    private final EmbeddingPort embeddingPort;

    public PgVectorKnowledgeRetriever(JdbcClient jdbcClient, EmbeddingPort embeddingPort) {
        this.jdbcClient = jdbcClient;
        this.embeddingPort = embeddingPort;
    }

    @Override
    public List<RetrievalResult> retrieve(String query, int topK) {
        requireText(query, "query");
        if (topK <= 0) {
            throw new IllegalArgumentException("topK must be greater than 0");
        }

        String embedding = VectorSql.toPgVectorLiteral(embeddingPort.embed(query));

        // pgvector <=> 返回 cosine distance；用 1 - distance 转成越大越相关的 score。
        // READY 过滤保证只检索已完成解析和索引的文档，避免返回处理中或失败数据。
        return jdbcClient.sql("""
                        SELECT d.id AS document_id,
                               d.filename AS filename,
                               c.id AS chunk_id,
                               c.content AS content,
                               1 - (c.embedding <=> CAST(:embedding AS vector)) AS score
                        FROM document_chunk c
                        JOIN knowledge_document d ON d.id = c.document_id
                        WHERE d.status = :status
                        ORDER BY c.embedding <=> CAST(:embedding AS vector)
                        LIMIT :topK
                        """)
                .param("embedding", embedding)
                .param("status", DocumentStatus.READY.name())
                .param("topK", topK)
                .query(RETRIEVAL_ROW_MAPPER)
                .list();
    }

    private static RetrievalResult mapResult(ResultSet rs, int rowNum) throws SQLException {
        return new RetrievalResult(
                rs.getObject("document_id", UUID.class),
                rs.getString("filename"),
                rs.getObject("chunk_id", UUID.class),
                rs.getString("content"),
                rs.getDouble("score")
        );
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
