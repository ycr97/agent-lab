package com.yy.agentlab.web;

import com.yy.agentlab.application.DocumentIngestionService;
import com.yy.agentlab.application.KnowledgeBaseService;
import com.yy.agentlab.web.dto.DocumentResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final DocumentIngestionService ingestionService;
    private final KnowledgeBaseService knowledgeBaseService;

    public DocumentController(DocumentIngestionService ingestionService, KnowledgeBaseService knowledgeBaseService) {
        this.ingestionService = ingestionService;
        this.knowledgeBaseService = knowledgeBaseService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DocumentResponse upload(@RequestPart("file") MultipartFile file) {
        return DocumentResponse.from(ingestionService.ingest(file));
    }

    @GetMapping
    public List<DocumentResponse> list() {
        return knowledgeBaseService.listDocuments().stream()
                .map(DocumentResponse::from)
                .toList();
    }
}
