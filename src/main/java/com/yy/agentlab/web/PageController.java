package com.yy.agentlab.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {

    @GetMapping(value = {
            "/",
            "/chat",
            "/knowledge",
            "/runs",
            "/settings",
            "/chat/{path:[^\\.]*}",
            "/knowledge/{path:[^\\.]*}",
            "/runs/{path:[^\\.]*}",
            "/settings/{path:[^\\.]*}"
    })
    public String spa() {
        return "forward:/index.html";
    }
}
