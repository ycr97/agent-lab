package com.example.javaagent.web;

import com.example.javaagent.application.KnowledgeBaseService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

@Controller
public class PageController {

    private final KnowledgeBaseService knowledgeBaseService;

    public PageController(KnowledgeBaseService knowledgeBaseService) {
        this.knowledgeBaseService = knowledgeBaseService;
    }

    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("documents", knowledgeBaseService.listDocuments());
        return "index";
    }

    @GetMapping("/documents/{documentId}")
    public String document(@PathVariable UUID documentId, Model model) {
        model.addAttribute("documentId", documentId);
        return "document";
    }
}
