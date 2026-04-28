package com.yy.agentlab.web;

import com.yy.agentlab.application.KnowledgeBaseService;
import com.yy.agentlab.domain.document.DocumentStatus;
import com.yy.agentlab.domain.document.KnowledgeDocument;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PageController.class)
class PageControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    KnowledgeBaseService knowledgeBaseService;

    @Test
    void rendersIndexWithDocuments() throws Exception {
        KnowledgeDocument document = new KnowledgeDocument(
                UUID.randomUUID(),
                "notes.md",
                "text/markdown",
                128,
                "notes.md",
                DocumentStatus.READY,
                null,
                Instant.parse("2026-04-28T00:00:00Z"),
                Instant.parse("2026-04-28T00:00:00Z")
        );
        when(knowledgeBaseService.listDocuments()).thenReturn(List.of(document));

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("AgentLab")))
                .andExpect(content().string(containsString("notes.md")))
                .andExpect(content().string(containsString("READY")));
    }

    @Test
    void rendersDocumentPlaceholder() throws Exception {
        UUID documentId = UUID.randomUUID();

        mockMvc.perform(get("/documents/{documentId}", documentId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("AgentLab Document")))
                .andExpect(content().string(containsString("/api/documents/{id}")));
    }
}
