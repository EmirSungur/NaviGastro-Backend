package com.navigastro.backend.controller;

import com.navigastro.backend.dto.CategoryRequest;
import com.navigastro.backend.dto.CategoryResponse;
import com.navigastro.backend.dto.ReorderRequest;
import com.navigastro.backend.security.CurrentUser;
import com.navigastro.backend.service.CategoryService;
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
@RequestMapping("/api/admin/{slug}/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public List<CategoryResponse> list(Authentication authentication, @PathVariable String slug) {
        return categoryService.listForAdmin(CurrentUser.id(authentication), slug);
    }

    @PostMapping
    public CategoryResponse create(
            Authentication authentication, @PathVariable String slug, @Valid @RequestBody CategoryRequest request) {
        return categoryService.create(CurrentUser.id(authentication), slug, request);
    }

    @PutMapping("/{categoryId}")
    public CategoryResponse update(
            Authentication authentication,
            @PathVariable String slug,
            @PathVariable UUID categoryId,
            @Valid @RequestBody CategoryRequest request) {
        return categoryService.update(CurrentUser.id(authentication), slug, categoryId, request);
    }

    @DeleteMapping("/{categoryId}")
    public void delete(Authentication authentication, @PathVariable String slug, @PathVariable UUID categoryId) {
        categoryService.delete(CurrentUser.id(authentication), slug, categoryId);
    }

    @PostMapping("/reorder")
    public void reorder(
            Authentication authentication, @PathVariable String slug, @Valid @RequestBody ReorderRequest request) {
        categoryService.reorder(CurrentUser.id(authentication), slug, request.orderedIds());
    }
}
