package com.yy.agentlab.infrastructure.persistence;

import com.yy.agentlab.domain.conversation.Conversation;
import com.yy.agentlab.domain.conversation.ConversationMessage;
import com.yy.agentlab.domain.conversation.MessageRole;
import com.yy.agentlab.domain.retrieval.Citation;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcConversationRepository {

    private static final TypeReference<List<Citation>> CITATIONS_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<Map<String, Object>> TOKEN_USAGE_TYPE = new TypeReference<>() {
    };

    private final JdbcClient jdbcClient;
    private final ObjectMapper objectMapper;

    public JdbcConversationRepository(JdbcClient jdbcClient, ObjectMapper objectMapper) {
        this.jdbcClient = jdbcClient;
        this.objectMapper = objectMapper;
    }

    public Conversation create(String title) {
        // 入库前拦截无效会话标题，避免写入后再由领域映射暴露脏数据。
        requireText(title, "title");

        return jdbcClient.sql("""
                        INSERT INTO conversation (title)
                        VALUES (:title)
                        RETURNING *
                        """)
                .param("title", title)
                .query(this::mapConversation)
                .single();
    }

    public ConversationMessage addMessage(
            UUID conversationId,
            MessageRole role,
            String content,
            List<Citation> citations,
            Map<String, Object> tokenUsage
    ) {
        Objects.requireNonNull(conversationId, "conversationId");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(content, "content");

        // JSONB 入库前先序列化，SQL 中再显式 cast，避免依赖驱动私有类型。
        String citationsJson = writeJson(citations == null ? List.of() : citations, "citations_json");
        String tokenUsageJson = writeJson(tokenUsage == null ? Map.of() : tokenUsage, "token_usage_json");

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
    }

    public List<ConversationMessage> findRecentMessages(UUID conversationId, int limit) {
        Objects.requireNonNull(conversationId, "conversationId");
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be greater than 0");
        }

        List<ConversationMessage> messages = jdbcClient.sql("""
                        SELECT *
                        FROM conversation_message
                        WHERE conversation_id = :conversationId
                        ORDER BY sequence DESC
                        LIMIT :limit
                        """)
                .param("conversationId", conversationId)
                .param("limit", limit)
                .query(this::mapMessage)
                .list();

        // 使用数据库单调序列稳定选出最新 N 条，再反转为对话消费需要的时间正序。
        List<ConversationMessage> chronological = new ArrayList<>(messages);
        Collections.reverse(chronological);
        return List.copyOf(chronological);
    }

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

    private Conversation mapConversation(ResultSet rs, int rowNum) throws SQLException {
        return new Conversation(
                rs.getObject("id", UUID.class),
                rs.getString("title"),
                instant(rs, "created_at"),
                instant(rs, "updated_at")
        );
    }

    private ConversationMessage mapMessage(ResultSet rs, int rowNum) throws SQLException {
        return new ConversationMessage(
                rs.getObject("id", UUID.class),
                rs.getObject("conversation_id", UUID.class),
                MessageRole.valueOf(rs.getString("role")),
                rs.getString("content"),
                readJson(rs.getString("citations_json"), CITATIONS_TYPE, "citations_json"),
                readJson(rs.getString("token_usage_json"), TOKEN_USAGE_TYPE, "token_usage_json"),
                instant(rs, "created_at")
        );
    }

    private String writeJson(Object value, String column) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize " + column + " as JSONB", ex);
        }
    }

    private <T> T readJson(String json, TypeReference<T> type, String column) {
        try {
            // 统一通过 TypeReference 还原复杂泛型，避免 List/Map 被反序列化成弱类型对象。
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialize " + column + " from JSONB", ex);
        }
    }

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
}
