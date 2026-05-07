package com.yy.agentlab.web;

import com.yy.agentlab.application.DocumentIngestionService;
import com.yy.agentlab.application.KnowledgeBaseService;
import com.yy.agentlab.domain.document.DocumentStatus;
import com.yy.agentlab.domain.document.KnowledgeDocument;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DocumentController.class)
class DocumentControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    DocumentIngestionService ingestionService;

    @MockitoBean
    KnowledgeBaseService knowledgeBaseService;

    @Test
    void listsDocuments() throws Exception {
        KnowledgeDocument document = document();
        when(knowledgeBaseService.listDocuments()).thenReturn(List.of(document));

        mockMvc.perform(get("/api/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(document.id().toString()))
                .andExpect(jsonPath("$[0].filename").value("notes.md"));
    }

    @Test
    void deletesDocument() throws Exception {
        UUID documentId = UUID.randomUUID();

        mockMvc.perform(delete("/api/documents/{documentId}", documentId))
                .andExpect(status().isNoContent());

        verify(knowledgeBaseService).deleteDocument(documentId);
    }

    @Test
    void retriesDocument() throws Exception {
        KnowledgeDocument document = document();
        when(ingestionService.retry(document.id())).thenReturn(document);

        mockMvc.perform(post("/api/documents/{documentId}/retry", document.id())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(document.id().toString()))
                .andExpect(jsonPath("$.status").value("READY"));
    }

    private static KnowledgeDocument document() {
        return new KnowledgeDocument(
                UUID.randomUUID(),
                "notes.md",
                "text/markdown",
                128,
                "files/notes.md",
                DocumentStatus.READY,
                null,
                Instant.parse("2026-05-05T00:00:00Z"),
                Instant.parse("2026-05-05T00:00:00Z")
        );
    }
}
