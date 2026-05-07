package com.yy.agentlab.web;

import com.yy.agentlab.application.DocumentIngestionService;
import com.yy.agentlab.application.KnowledgeBaseService;
import com.yy.agentlab.web.dto.DocumentDetailResponse;
import com.yy.agentlab.web.dto.DocumentResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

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

    @GetMapping("/{documentId}")
    public DocumentDetailResponse get(@PathVariable UUID documentId) {
        return DocumentDetailResponse.from(knowledgeBaseService.getDocument(documentId));
    }

    @DeleteMapping("/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID documentId) {
        knowledgeBaseService.deleteDocument(documentId);
    }

    @PostMapping("/{documentId}/retry")
    public DocumentResponse retry(@PathVariable UUID documentId) {
        return DocumentResponse.from(ingestionService.retry(documentId));
    }
}
