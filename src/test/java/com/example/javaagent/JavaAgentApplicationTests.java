package com.example.javaagent;

import com.example.javaagent.infrastructure.persistence.JdbcConversationRepository;
import com.example.javaagent.infrastructure.persistence.JdbcDocumentRepository;
import com.example.javaagent.infrastructure.vector.KnowledgeRetriever;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = {
        "spring.ai.dashscope.api-key=test",
        "spring.flyway.enabled=false",
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration",
        "spring.thymeleaf.check-template-location=false"
})
class JavaAgentApplicationTests {

    // context smoke test 只验证 Spring 装配，不连接真实数据库。
    @MockitoBean
    JdbcConversationRepository conversationRepository;

    @MockitoBean
    JdbcDocumentRepository documentRepository;

    @MockitoBean
    KnowledgeRetriever knowledgeRetriever;

    @Test
    void contextLoads() {
    }
}
