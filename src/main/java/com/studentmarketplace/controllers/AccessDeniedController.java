package com.studentmarketplace.controllers;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AccessDeniedController {
    @GetMapping(path = {"/access-denied", "/views/access-denied/index.html"}, produces = MediaType.TEXT_HTML_VALUE)
    public String showPage() {
        return "error/access-denied";
    }
}
