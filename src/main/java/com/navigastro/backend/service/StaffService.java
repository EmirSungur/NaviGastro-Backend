package com.navigastro.backend.service;

import com.navigastro.backend.dto.StaffRequest;
import com.navigastro.backend.dto.StaffResponse;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.entity.StaffMember;
import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.exception.NotFoundException;
import com.navigastro.backend.repository.StaffMemberRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StaffService {

    private final StaffMemberRepository staffRepository;
    private final RestaurantService restaurantService;
    private final FileStorageService fileStorageService;

    public List<StaffResponse> listForAdmin(UUID userId, String slug) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        return staffRepository.findByRestaurantIdOrderBySortOrderAsc(restaurant.getId()).stream()
                .map(StaffResponse::from)
                .toList();
    }

    @Transactional
    public StaffResponse create(UUID userId, String slug, StaffRequest request) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        StaffMember staff = new StaffMember();
        staff.setRestaurantId(restaurant.getId());
        // Yeni personel listenin sonuna eklenir.
        staff.setSortOrder(staffRepository.findByRestaurantIdOrderBySortOrderAsc(restaurant.getId()).size());
        apply(staff, request);
        return StaffResponse.from(staffRepository.save(staff));
    }

    @Transactional
    public StaffResponse update(UUID userId, String slug, UUID staffId, StaffRequest request) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        StaffMember staff = requireOwned(restaurant.getId(), staffId);
        String oldPhoto = staff.getPhotoUrl();
        apply(staff, request);
        StaffMember saved = staffRepository.save(staff);
        deletePhotoIfReplaced(restaurant.getId(), oldPhoto, saved.getPhotoUrl());
        return StaffResponse.from(saved);
    }

    @Transactional
    public void delete(UUID userId, String slug, UUID staffId) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        StaffMember staff = requireOwned(restaurant.getId(), staffId);
        staffRepository.delete(staff);
        deletePhotoIfReplaced(restaurant.getId(), staff.getPhotoUrl(), null);
    }

    @Transactional
    public void reorder(UUID userId, String slug, List<UUID> orderedIds) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        int index = 0;
        for (UUID id : orderedIds) {
            StaffMember staff = requireOwned(restaurant.getId(), id);
            staff.setSortOrder(index++);
            staffRepository.save(staff);
        }
    }

    private StaffMember requireOwned(UUID restaurantId, UUID staffId) {
        return staffRepository
                .findByIdAndRestaurantId(staffId, restaurantId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.STAFF_NOT_FOUND, "Personel bulunamadı: " + staffId));
    }

    private void apply(StaffMember staff, StaffRequest r) {
        staff.setFullName(r.fullName().trim());
        staff.setPhotoUrl(r.photoUrl() == null || r.photoUrl().isBlank() ? null : r.photoUrl());
    }

    /** Fotoğraf değiştirildi ya da personel silindi: eski dosya diskte artık gereksiz. */
    private void deletePhotoIfReplaced(UUID restaurantId, String oldUrl, String newUrl) {
        if (oldUrl != null && !oldUrl.equals(newUrl)) {
            fileStorageService.delete(restaurantId, FileStorageService.relativePathFromUrl(oldUrl));
        }
    }
}
