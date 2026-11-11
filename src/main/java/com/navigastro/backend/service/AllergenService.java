package com.navigastro.backend.service;

import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.dto.AllergenRequest;
import com.navigastro.backend.dto.AllergenResponse;
import com.navigastro.backend.entity.Allergen;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.exception.NotFoundException;
import com.navigastro.backend.repository.AllergenRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AllergenService {

    private final AllergenRepository allergenRepository;
    private final RestaurantService restaurantService;

    /** Alerjenler menüde her zaman herkese açıktır, auth gerektirmez. */
    public List<AllergenResponse> listPublic(UUID restaurantId) {
        return allergenRepository.findByRestaurantIdOrderBySortOrderAsc(restaurantId).stream()
                .map(AllergenResponse::from)
                .toList();
    }

    public List<AllergenResponse> listForAdmin(UUID userId, String slug) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        return allergenRepository.findByRestaurantIdOrderBySortOrderAsc(restaurant.getId()).stream()
                .map(AllergenResponse::from)
                .toList();
    }

    @Transactional
    public AllergenResponse create(UUID userId, String slug, AllergenRequest request) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        Allergen allergen = new Allergen();
        allergen.setRestaurantId(restaurant.getId());
        apply(allergen, request);
        return AllergenResponse.from(allergenRepository.save(allergen));
    }

    @Transactional
    public AllergenResponse update(UUID userId, String slug, UUID allergenId, AllergenRequest request) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        Allergen allergen = requireOwned(restaurant.getId(), allergenId);
        apply(allergen, request);
        return AllergenResponse.from(allergenRepository.save(allergen));
    }

    @Transactional
    public void delete(UUID userId, String slug, UUID allergenId) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        allergenRepository.delete(requireOwned(restaurant.getId(), allergenId));
    }

    private Allergen requireOwned(UUID restaurantId, UUID allergenId) {
        return allergenRepository
                .findByIdAndRestaurantId(allergenId, restaurantId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.ALLERGEN_NOT_FOUND, "Alerjen bulunamadı: " + allergenId));
    }

    private void apply(Allergen allergen, AllergenRequest r) {
        allergen.setName(r.name());
        if (r.color() != null) allergen.setColor(r.color());
        if (r.sortOrder() != null) allergen.setSortOrder(r.sortOrder());
    }
}
