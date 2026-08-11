package com.navigastro.backend.controller;

import com.navigastro.backend.dto.DeleteUploadRequest;
import com.navigastro.backend.dto.UploadResponse;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.security.CurrentUser;
import com.navigastro.backend.service.FileStorageService;
import com.navigastro.backend.service.RestaurantService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/admin/{slug}/uploads")
@RequiredArgsConstructor
public class UploadController {

    private final FileStorageService fileStorageService;
    private final RestaurantService restaurantService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UploadResponse upload(
            Authentication authentication,
            @PathVariable String slug,
            @RequestParam("context") String context,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request) {
        Restaurant restaurant = restaurantService.requireAdminAccess(CurrentUser.id(authentication), slug);
        String relativePath = fileStorageService.store(restaurant.getId(), context, file);
        String url = ServletUriComponentsBuilder.fromContextPath(request)
                .path("/uploads/")
                .path(relativePath)
                .toUriString();
        return new UploadResponse(url);
    }

    @DeleteMapping
    public void delete(
            Authentication authentication, @PathVariable String slug, @Valid @RequestBody DeleteUploadRequest request) {
        Restaurant restaurant = restaurantService.requireAdminAccess(CurrentUser.id(authentication), slug);
        String relativePath = FileStorageService.relativePathFromUrl(request.url());
        fileStorageService.delete(restaurant.getId(), relativePath);
    }
}
