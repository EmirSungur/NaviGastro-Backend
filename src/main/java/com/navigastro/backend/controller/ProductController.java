package com.navigastro.backend.controller;

import com.navigastro.backend.dto.ProductRequest;
import com.navigastro.backend.dto.ProductResponse;
import com.navigastro.backend.dto.ReorderRequest;
import com.navigastro.backend.security.CurrentUser;
import com.navigastro.backend.service.ProductService;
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
@RequestMapping("/api/admin/{slug}/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping
    public List<ProductResponse> list(Authentication authentication, @PathVariable String slug) {
        return productService.listForAdmin(CurrentUser.id(authentication), slug);
    }

    @PostMapping
    public ProductResponse create(
            Authentication authentication, @PathVariable String slug, @Valid @RequestBody ProductRequest request) {
        return productService.create(CurrentUser.id(authentication), slug, request);
    }

    @PutMapping("/{productId}")
    public ProductResponse update(
            Authentication authentication,
            @PathVariable String slug,
            @PathVariable UUID productId,
            @Valid @RequestBody ProductRequest request) {
        return productService.update(CurrentUser.id(authentication), slug, productId, request);
    }

    @DeleteMapping("/{productId}")
    public void delete(Authentication authentication, @PathVariable String slug, @PathVariable UUID productId) {
        productService.delete(CurrentUser.id(authentication), slug, productId);
    }

    @PostMapping("/reorder")
    public void reorder(
            Authentication authentication, @PathVariable String slug, @Valid @RequestBody ReorderRequest request) {
        productService.reorder(CurrentUser.id(authentication), slug, request.orderedIds());
    }
}
