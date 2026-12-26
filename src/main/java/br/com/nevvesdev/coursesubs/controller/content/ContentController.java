package br.com.nevvesdev.coursesubs.controller.content;

import java.util.List;
import java.util.UUID;

import br.com.nevvesdev.coursesubs.service.content.ContentService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ContentController {

    private final ContentService contentService;

    public ContentController(ContentService contentService) {
        this.contentService = contentService;
    }

    @GetMapping("/api/v1/content/lessons")
    public List<String> aulas(@AuthenticationPrincipal Jwt jwt) {
        return contentService.listarAulas(UUID.fromString(jwt.getSubject()));
    }
}