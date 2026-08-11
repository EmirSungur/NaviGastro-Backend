package com.navigastro.backend.controller;

import com.navigastro.backend.dto.AllergenRequest;
import com.navigastro.backend.dto.AllergenResponse;
import com.navigastro.backend.security.CurrentUser;
import com.navigastro.backend.service.AllergenService;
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
@RequestMapping("/api/admin/{slug}/allergens")
@RequiredArgsConstructor
public class AllergenController {

    private final AllergenService allergenService;

    @GetMapping
    public List<AllergenResponse> list(Authentication authentication, @PathVariable String slug) {
        return allergenService.listForAdmin(CurrentUser.id(authentication), slug);
    }

    @PostMapping
    public AllergenResponse create(
            Authentication authentication, @PathVariable String slug, @Valid @RequestBody AllergenRequest request) {
        return allergenService.create(CurrentUser.id(authentication), slug, request);
    }

    @PutMapping("/{allergenId}")
    public AllergenResponse update(
            Authentication authentication,
            @PathVariable String slug,
            @PathVariable UUID allergenId,
            @Valid @RequestBody AllergenRequest request) {
        return allergenService.update(CurrentUser.id(authentication), slug, allergenId, request);
    }

    @DeleteMapping("/{allergenId}")
    public void delete(Authentication authentication, @PathVariable String slug, @PathVariable UUID allergenId) {
        allergenService.delete(CurrentUser.id(authentication), slug, allergenId);
    }
}
