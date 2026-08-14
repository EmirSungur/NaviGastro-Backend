package com.navigastro.backend.controller;

import com.navigastro.backend.dto.ReorderRequest;
import com.navigastro.backend.dto.TagRequest;
import com.navigastro.backend.dto.TagResponse;
import com.navigastro.backend.security.CurrentUser;
import com.navigastro.backend.service.TagService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/{slug}/tags")
@RequiredArgsConstructor
public class TagController {

    private final TagService tagService;

    @GetMapping
    public List<TagResponse> list(Authentication authentication, @PathVariable String slug) {
        return tagService.listForAdmin(CurrentUser.id(authentication), slug);
    }

    @PostMapping
    public TagResponse create(
            Authentication authentication, @PathVariable String slug, @Valid @RequestBody TagRequest request) {
        return tagService.create(CurrentUser.id(authentication), slug, request);
    }

    @PutMapping("/{tagId}")
    public TagResponse update(
            Authentication authentication,
            @PathVariable String slug,
            @PathVariable UUID tagId,
            @Valid @RequestBody TagRequest request) {
        return tagService.update(CurrentUser.id(authentication), slug, tagId, request);
    }

    @DeleteMapping("/{tagId}")
    public void delete(Authentication authentication, @PathVariable String slug, @PathVariable UUID tagId) {
        tagService.delete(CurrentUser.id(authentication), slug, tagId);
    }

    @PostMapping("/reorder")
    public void reorder(
            Authentication authentication, @PathVariable String slug, @Valid @RequestBody ReorderRequest request) {
        tagService.reorder(CurrentUser.id(authentication), slug, request.orderedIds());
    }
}
