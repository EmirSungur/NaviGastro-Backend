package com.navigastro.backend.service;

import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.dto.TagRequest;
import com.navigastro.backend.dto.TagResponse;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.entity.Tag;
import com.navigastro.backend.exception.NotFoundException;
import com.navigastro.backend.repository.TagRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TagService {

    private final TagRepository tagRepository;
    private final RestaurantService restaurantService;

    /** Etiketler menüde her zaman herkese açıktır, auth gerektirmez. */
    public List<TagResponse> listPublic(UUID restaurantId) {
        return tagRepository.findByRestaurantIdOrderBySortOrderAsc(restaurantId).stream()
                .map(TagResponse::from)
                .toList();
    }

    public List<TagResponse> listForAdmin(UUID userId, String slug) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        return tagRepository.findByRestaurantIdOrderBySortOrderAsc(restaurant.getId()).stream()
                .map(TagResponse::from)
                .toList();
    }

    @Transactional
    public TagResponse create(UUID userId, String slug, TagRequest request) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        Tag tag = new Tag();
        tag.setRestaurantId(restaurant.getId());
        apply(tag, request);
        return TagResponse.from(tagRepository.save(tag));
    }

    @Transactional
    public TagResponse update(UUID userId, String slug, UUID tagId, TagRequest request) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        Tag tag = requireOwned(restaurant.getId(), tagId);
        apply(tag, request);
        return TagResponse.from(tagRepository.save(tag));
    }

    @Transactional
    public void delete(UUID userId, String slug, UUID tagId) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        tagRepository.delete(requireOwned(restaurant.getId(), tagId));
    }

    @Transactional
    public void reorder(UUID userId, String slug, List<UUID> orderedIds) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        int index = 0;
        for (UUID id : orderedIds) {
            Tag tag = requireOwned(restaurant.getId(), id);
            tag.setSortOrder(index++);
            tagRepository.save(tag);
        }
    }

    private Tag requireOwned(UUID restaurantId, UUID tagId) {
        return tagRepository
                .findByIdAndRestaurantId(tagId, restaurantId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.TAG_NOT_FOUND, "Etiket bulunamadı: " + tagId));
    }

    private void apply(Tag tag, TagRequest r) {
        tag.setName(r.name());
        if (r.emoji() != null) tag.setEmoji(r.emoji());
        if (r.color() != null) tag.setColor(r.color());
        if (r.isQuickFilter() != null) tag.setIsQuickFilter(r.isQuickFilter());
        if (r.sortOrder() != null) tag.setSortOrder(r.sortOrder());
    }
}
