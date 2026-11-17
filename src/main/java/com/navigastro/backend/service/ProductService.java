package com.navigastro.backend.service;

import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.dto.ProductRequest;
import com.navigastro.backend.dto.ProductResponse;
import com.navigastro.backend.entity.Allergen;
import com.navigastro.backend.entity.Category;
import com.navigastro.backend.entity.Product;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.entity.Tag;
import com.navigastro.backend.exception.BadRequestException;
import com.navigastro.backend.exception.NotFoundException;
import com.navigastro.backend.repository.AllergenRepository;
import com.navigastro.backend.repository.CategoryRepository;
import com.navigastro.backend.repository.ProductRepository;
import com.navigastro.backend.repository.TagRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final AllergenRepository allergenRepository;
    private final TagRepository tagRepository;
    private final RestaurantService restaurantService;

    @Transactional(readOnly = true)
    public List<ProductResponse> listForAdmin(UUID userId, String slug) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        return productRepository.findByRestaurantIdOrderBySortOrderAsc(restaurant.getId()).stream()
                .map(ProductResponse::from)
                .toList();
    }

    @Transactional
    public ProductResponse create(UUID userId, String slug, ProductRequest request) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        Product product = new Product();
        product.setRestaurantId(restaurant.getId());
        apply(product, restaurant.getId(), request);
        return ProductResponse.from(productRepository.save(product));
    }

    @Transactional
    public ProductResponse update(UUID userId, String slug, UUID productId, ProductRequest request) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        Product product = requireOwned(restaurant.getId(), productId);
        apply(product, restaurant.getId(), request);
        return ProductResponse.from(productRepository.save(product));
    }

    @Transactional
    public void delete(UUID userId, String slug, UUID productId) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        productRepository.delete(requireOwned(restaurant.getId(), productId));
    }

    @Transactional
    public void reorder(UUID userId, String slug, List<UUID> orderedIds) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        int index = 0;
        for (UUID id : orderedIds) {
            Product product = requireOwned(restaurant.getId(), id);
            product.setSortOrder(index++);
            productRepository.save(product);
        }
    }

    private Product requireOwned(UUID restaurantId, UUID productId) {
        return productRepository
                .findByIdAndRestaurantId(productId, restaurantId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.PRODUCT_NOT_FOUND, "Ürün bulunamadı: " + productId));
    }

    private void apply(Product product, UUID restaurantId, ProductRequest r) {
        Set<Category> categories = resolveCategories(restaurantId, r.categoryIds());
        product.setCategories(categories);
        product.setPrimaryCategoryId(resolvePrimary(categories, r.primaryCategoryId()));

        product.setName(r.name());
        product.setDescription(r.description());
        product.setIngredients(r.ingredients());
        product.setPrice(r.price());
        product.setDiscountPrice(r.discountPrice());
        if (r.isSoldOut() != null) product.setIsSoldOut(r.isSoldOut());
        applyTimedPrice(product, r);
        product.setImageUrl(r.imageUrl());
        product.setGalleryUrls(r.galleryUrls() != null ? r.galleryUrls() : new ArrayList<>());
        product.setCalories(r.calories());
        product.setProteinG(r.proteinG());
        product.setCarbsG(r.carbsG());
        product.setFatG(r.fatG());
        if (r.isActive() != null) product.setIsActive(r.isActive());
        if (r.sortOrder() != null) product.setSortOrder(r.sortOrder());

        product.setAllergens(resolveAllergens(restaurantId, r.allergenIds()));
        product.setTags(resolveTags(restaurantId, r.tagIds()));
    }

    /** Zamanlı fiyat: üç alan birlikte verilir; fiyat normal fiyattan düşük, başlangıç ve bitiş farklı olmalı (gece yarısını aşan aralık serbest). */
    private void applyTimedPrice(Product product, ProductRequest r) {
        boolean none = r.timedPrice() == null && isBlank(r.timedStart()) && isBlank(r.timedEnd());
        if (none) {
            product.setTimedPrice(null);
            product.setTimedStart(null);
            product.setTimedEnd(null);
            return;
        }
        if (r.timedPrice() == null || isBlank(r.timedStart()) || isBlank(r.timedEnd())) {
            throw new BadRequestException(ErrorCode.INVALID_TIMED_PRICE, "Zamanlı fiyat için fiyat, başlangıç ve bitiş saati birlikte verilmeli");
        }
        java.time.LocalTime start;
        java.time.LocalTime end;
        try {
            start = java.time.LocalTime.parse(r.timedStart());
            end = java.time.LocalTime.parse(r.timedEnd());
        } catch (java.time.format.DateTimeParseException e) {
            throw new BadRequestException(ErrorCode.INVALID_TIMED_PRICE, "Saat biçimi SS:DD olmalı");
        }
        if (start.equals(end)
                || r.timedPrice().signum() < 0
                || r.timedPrice().compareTo(r.price()) >= 0) {
            throw new BadRequestException(ErrorCode.INVALID_TIMED_PRICE, "Zamanlı fiyat normal fiyattan düşük olmalı; başlangıç ve bitiş saati farklı olmalı");
        }
        product.setTimedPrice(r.timedPrice());
        product.setTimedStart(start);
        product.setTimedEnd(end);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /** Ana kategori seçili kategorilerden biri olmalı; verilmezse istekteki ilk kategori ana olur; kategori yoksa ana da yoktur. */
    private static UUID resolvePrimary(Set<Category> categories, UUID requested) {
        if (categories.isEmpty()) {
            return null;
        }
        if (requested == null) {
            return categories.iterator().next().getId();
        }
        boolean inList = categories.stream().anyMatch(c -> c.getId().equals(requested));
        if (!inList) {
            throw new BadRequestException(
                    ErrorCode.INVALID_CATEGORY, "Ana kategori, ürünün seçili kategorilerinden biri olmalı");
        }
        return requested;
    }

    private Set<Category> resolveCategories(UUID restaurantId, List<UUID> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return new LinkedHashSet<>();
        }
        Set<UUID> wanted = new LinkedHashSet<>(categoryIds);
        List<Category> found = new ArrayList<>();
        for (UUID id : wanted) {
            found.add(categoryRepository
                    .findByIdAndRestaurantId(id, restaurantId)
                    .orElseThrow(() -> new BadRequestException(
                            ErrorCode.INVALID_CATEGORY,
                            "Geçersiz kategori: başka bir restorana ait veya var olmayan bir kategori")));
        }
        return new LinkedHashSet<>(found);
    }

    private Set<Allergen> resolveAllergens(UUID restaurantId, List<UUID> allergenIds) {
        if (allergenIds == null || allergenIds.isEmpty()) {
            return new LinkedHashSet<>();
        }
        List<Allergen> found = allergenRepository.findByIdInAndRestaurantId(allergenIds, restaurantId);
        if (found.size() != new HashSet<>(allergenIds).size()) {
            throw new BadRequestException(
                    ErrorCode.INVALID_ALLERGENS,
                    "Geçersiz allergen_ids: başka bir restorana ait veya var olmayan bir alerjen eklenmeye çalışıldı");
        }
        return new LinkedHashSet<>(found);
    }

    private Set<Tag> resolveTags(UUID restaurantId, List<UUID> tagIds) {
        if (tagIds == null || tagIds.isEmpty()) {
            return new LinkedHashSet<>();
        }
        List<Tag> found = tagRepository.findByIdInAndRestaurantId(tagIds, restaurantId);
        if (found.size() != new HashSet<>(tagIds).size()) {
            throw new BadRequestException(
                    ErrorCode.INVALID_TAGS,
                    "Geçersiz tag_ids: başka bir restorana ait veya var olmayan bir etiket eklenmeye çalışıldı");
        }
        return new LinkedHashSet<>(found);
    }
}
