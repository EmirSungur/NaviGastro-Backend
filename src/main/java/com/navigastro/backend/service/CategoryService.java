package com.navigastro.backend.service;

import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.dto.CategoryRequest;
import com.navigastro.backend.dto.CategoryResponse;
import com.navigastro.backend.entity.Category;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.exception.NotFoundException;
import com.navigastro.backend.repository.CategoryRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final RestaurantService restaurantService;

    public List<CategoryResponse> listPublic(UUID restaurantId) {
        return categoryRepository.findByRestaurantIdAndIsActiveTrueOrderBySortOrderAsc(restaurantId).stream()
                .map(CategoryResponse::from)
                .toList();
    }

    public List<CategoryResponse> listForAdmin(UUID userId, String slug) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        return categoryRepository.findByRestaurantIdOrderBySortOrderAsc(restaurant.getId()).stream()
                .map(CategoryResponse::from)
                .toList();
    }

    @Transactional
    public CategoryResponse create(UUID userId, String slug, CategoryRequest request) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        Category category = new Category();
        category.setRestaurantId(restaurant.getId());
        apply(category, request);
        return CategoryResponse.from(categoryRepository.save(category));
    }

    @Transactional
    public CategoryResponse update(UUID userId, String slug, UUID categoryId, CategoryRequest request) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        Category category = requireOwned(restaurant.getId(), categoryId);
        apply(category, request);
        return CategoryResponse.from(categoryRepository.save(category));
    }

    @Transactional
    public void delete(UUID userId, String slug, UUID categoryId) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        categoryRepository.delete(requireOwned(restaurant.getId(), categoryId));
    }

    @Transactional
    public void reorder(UUID userId, String slug, List<UUID> orderedIds) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        int index = 0;
        for (UUID id : orderedIds) {
            Category category = requireOwned(restaurant.getId(), id);
            category.setSortOrder(index++);
            categoryRepository.save(category);
        }
    }

    private Category requireOwned(UUID restaurantId, UUID categoryId) {
        return categoryRepository
                .findByIdAndRestaurantId(categoryId, restaurantId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.CATEGORY_NOT_FOUND, "Kategori bulunamadı: " + categoryId));
    }

    private void apply(Category category, CategoryRequest r) {
        category.setName(r.name());
        category.setImageUrl(r.imageUrl());
        if (r.sortOrder() != null) category.setSortOrder(r.sortOrder());
        if (r.isActive() != null) category.setIsActive(r.isActive());
        if (r.isWide() != null) category.setIsWide(r.isWide());
        if (r.autoImage() != null) category.setAutoImage(r.autoImage());
    }
}
