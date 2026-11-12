package com.navigastro.backend.controller;

import com.navigastro.backend.dto.FeedbackRequest;
import com.navigastro.backend.dto.PublicMenuResponse;
import com.navigastro.backend.service.FeedbackService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import com.navigastro.backend.service.MenuService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/menu")
@RequiredArgsConstructor
public class PublicMenuController {

    private final MenuService menuService;
    private final FeedbackService feedbackService;

    /** Herkese açık — /menu/[slug]?t=token frontend rotasının karşılığı. */
    @GetMapping("/{slug}")
    public PublicMenuResponse getMenu(
            @PathVariable String slug, @RequestParam(value = "t", required = false) String token) {
        return menuService.getPublicMenu(slug, token);
    }

    /** Müşteri değerlendirmesi: veritabanına yazılmaz, restoranın değerlendirme e-postasına gönderilir. */
    @PostMapping("/{slug}/feedback")
    public void sendFeedback(
            @PathVariable String slug,
            @RequestParam(value = "t", required = false) String token,
            @Valid @RequestBody FeedbackRequest request,
            HttpServletRequest http) {
        feedbackService.submit(slug, token, http.getRemoteAddr(), request);
    }
}
