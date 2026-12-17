package com.studentmarketplace.controllers;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AccessDeniedController {
    @GetMapping(path = {"/access-denied", "/views/access-denied/index.html"}, produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<Resource> showPage() {
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML)
                .body(new ClassPathResource("views/access-denied/index.html"));
    }
}
