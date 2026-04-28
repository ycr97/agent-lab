package com.example.javaagent.infrastructure.persistence;

import com.example.javaagent.domain.conversation.Conversation;
import com.example.javaagent.domain.conversation.ConversationMessage;
import com.example.javaagent.domain.conversation.MessageRole;
import com.example.javaagent.domain.document.DocumentStatus;
import com.example.javaagent.domain.document.KnowledgeDocument;
import com.example.javaagent.domain.retrieval.Citation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@SpringBootTest(properties = {
        "spring.ai.dashscope.api-key=test",
        "spring.thymeleaf.check-template-location=false"
})
class JdbcRepositoryTest {

    private static final DockerImageName PGVECTOR_IMAGE = DockerImageName.parse("pgvector/pgvector:pg16")
            .asCompatibleSubstituteFor("postgres");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(PGVECTOR_IMAGE)
            .withDatabaseName("java_agent")
            .withUsername("java_agent")
            .withPassword("java_agent");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    JdbcDocumentRepository documentRepository;

    @Autowired
    JdbcConversationRepository conversationRepository;

    @Autowired
    JdbcClient jdbcClient;

    @Test
    void createsAndUpdatesDocumentStatus() {
        KnowledgeDocument created = documentRepository.create("handbook.pdf", "application/pdf", 1234L, "files/handbook.pdf");

        assertThat(created.id()).isNotNull();
        assertThat(created.status()).isEqualTo(DocumentStatus.PENDING);
        assertThat(created.errorMessage()).isNull();
        assertThat(created.createdAt()).isNotNull();
        assertThat(created.updatedAt()).isNotNull();

        DocumentStatusRow inserted = findDocumentStatus(created.id());

        assertThat(inserted.status()).isEqualTo(DocumentStatus.PENDING);
        assertThat(inserted.errorMessage()).isNull();
        assertThat(inserted.createdAt()).isEqualTo(created.createdAt());
        assertThat(inserted.updatedAt()).isEqualTo(created.updatedAt());

        documentRepository.updateStatus(created.id(), DocumentStatus.READY, null);

        DocumentStatusRow updated = findDocumentStatus(created.id());

        assertThat(updated.status()).isEqualTo(DocumentStatus.READY);
        assertThat(updated.errorMessage()).isNull();
        assertThat(updated.updatedAt()).isAfterOrEqualTo(inserted.updatedAt());
    }

    @Test
    void storesConversationMessagesWithJsonbAndReturnsRecentMessagesChronologically() throws InterruptedException {
        Conversation conversation = conversationRepository.create("Task 6 chat");
        Citation citation = new Citation(UUID.randomUUID(), "handbook.pdf", UUID.randomUUID(), "important snippet", 0.92);
        Map<String, Object> tokenUsage = Map.of(
                "promptTokens", 12,
                "completionTokens", 8,
                "model", "qwen-plus"
        );

        conversationRepository.addMessage(conversation.id(), MessageRole.SYSTEM, "system prompt", List.of(), Map.of());
        Thread.sleep(5);
        ConversationMessage userMessage = conversationRepository.addMessage(
                conversation.id(),
                MessageRole.USER,
                "question",
                List.of(citation),
                tokenUsage
        );
        Thread.sleep(5);
        ConversationMessage assistantMessage = conversationRepository.addMessage(
                conversation.id(),
                MessageRole.ASSISTANT,
                "answer",
                List.of(),
                Map.of("completionTokens", 20)
        );

        assertThat(userMessage.citations()).containsExactly(citation);
        assertThat(userMessage.tokenUsage()).containsAllEntriesOf(tokenUsage);

        List<ConversationMessage> recent = conversationRepository.findRecentMessages(conversation.id(), 2);

        assertThat(recent)
                .extracting(ConversationMessage::id)
                .containsExactly(userMessage.id(), assistantMessage.id());
        assertThat(recent.get(0).citations()).containsExactly(citation);
        assertThat(recent.get(0).tokenUsage()).containsAllEntriesOf(tokenUsage);
    }

    private DocumentStatusRow findDocumentStatus(UUID id) {
        return jdbcClient.sql("""
                        SELECT status, error_message, created_at, updated_at
                        FROM knowledge_document
                        WHERE id = :id
                        """)
                .param("id", id)
                .query((rs, rowNum) -> new DocumentStatusRow(
                        DocumentStatus.valueOf(rs.getString("status")),
                        rs.getString("error_message"),
                        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                        rs.getObject("updated_at", OffsetDateTime.class).toInstant()
                ))
                .single();
    }

    private record DocumentStatusRow(
            DocumentStatus status,
            String errorMessage,
            Instant createdAt,
            Instant updatedAt
    ) {
    }
}
