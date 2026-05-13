package com.yy.agentlab;

import com.yy.agentlab.infrastructure.persistence.JdbcConversationRepository;
import com.yy.agentlab.infrastructure.persistence.JdbcDocumentRepository;
import com.yy.agentlab.infrastructure.vector.KnowledgeRetriever;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;

@SpringBootTest(properties = {
        "spring.ai.dashscope.api-key=test",
        "spring.flyway.enabled=false",
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration",
        "spring.thymeleaf.check-template-location=false"
})
class AgentLabApplicationTests {

    // context smoke test 只验证 Spring 装配，不连接真实数据库。
    @MockitoBean
    JdbcConversationRepository conversationRepository;

    @MockitoBean
    JdbcDocumentRepository documentRepository;

    @MockitoBean
    KnowledgeRetriever knowledgeRetriever;

    @MockitoBean
    PlatformTransactionManager transactionManager;

    @Test
    void contextLoads() {
    }
}
