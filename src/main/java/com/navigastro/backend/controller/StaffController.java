package com.navigastro.backend.controller;

import com.navigastro.backend.dto.ReorderRequest;
import com.navigastro.backend.dto.StaffRequest;
import com.navigastro.backend.dto.StaffResponse;
import com.navigastro.backend.security.CurrentUser;
import com.navigastro.backend.service.StaffService;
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

/** Müşteri değerlendirme formunda gösterilen personel listesi. */
@RestController
@RequestMapping("/api/admin/{slug}/staff")
@RequiredArgsConstructor
public class StaffController {

    private final StaffService staffService;

    @GetMapping
    public List<StaffResponse> list(Authentication authentication, @PathVariable String slug) {
        return staffService.listForAdmin(CurrentUser.id(authentication), slug);
    }

    @PostMapping
    public StaffResponse create(
            Authentication authentication, @PathVariable String slug, @Valid @RequestBody StaffRequest request) {
        return staffService.create(CurrentUser.id(authentication), slug, request);
    }

    @PutMapping("/{staffId}")
    public StaffResponse update(
            Authentication authentication,
            @PathVariable String slug,
            @PathVariable UUID staffId,
            @Valid @RequestBody StaffRequest request) {
        return staffService.update(CurrentUser.id(authentication), slug, staffId, request);
    }

    @DeleteMapping("/{staffId}")
    public void delete(Authentication authentication, @PathVariable String slug, @PathVariable UUID staffId) {
        staffService.delete(CurrentUser.id(authentication), slug, staffId);
    }

    @PostMapping("/reorder")
    public void reorder(
            Authentication authentication, @PathVariable String slug, @Valid @RequestBody ReorderRequest request) {
        staffService.reorder(CurrentUser.id(authentication), slug, request.orderedIds());
    }
}
