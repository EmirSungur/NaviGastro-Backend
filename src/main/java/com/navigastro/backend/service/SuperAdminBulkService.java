package com.navigastro.backend.service;

import com.navigastro.backend.dto.BulkUserActionRequest;
import com.navigastro.backend.dto.BulkUserActionResponse;
import com.navigastro.backend.entity.User;
import com.navigastro.backend.exception.ApiException;
import com.navigastro.backend.exception.BadRequestException;
import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.repository.UserRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Toplu kullanıcı işlemleri. Bu sınıf bilerek işlem (transaction) başlatmaz: her kullanıcı için
 * {@link SuperAdminUserService} kendi işlemini açar, böylece biri reddedilince (ör. son süper admin)
 * diğerlerinin başarısı geri alınmaz. Kuralların kendisi (kendini devre dışı bırakma yok vb.) tek tek uygulanır.
 */
@Service
@RequiredArgsConstructor
public class SuperAdminBulkService {

    private static final int MAX_USERS = 200;

    private final SuperAdminUserService userService;
    private final UserRepository userRepository;

    public BulkUserActionResponse apply(UUID actingUserId, BulkUserActionRequest request) {
        List<UUID> ids = request.userIds().stream().distinct().toList();
        if (ids.size() > MAX_USERS) {
            throw new BadRequestException(ErrorCode.VALIDATION_FAILED, "Tek seferde en fazla " + MAX_USERS + " kullanıcı");
        }
        if (request.action() == BulkUserActionRequest.BulkAction.ADD_RESTAURANT && request.restaurantId() == null) {
            throw new BadRequestException(ErrorCode.VALIDATION_FAILED, "Restoran seçilmeli");
        }

        int succeeded = 0;
        List<BulkUserActionResponse.Failure> failures = new ArrayList<>();
        for (UUID id : ids) {
            try {
                switch (request.action()) {
                    case ENABLE -> userService.setActive(actingUserId, id, true);
                    case DISABLE -> userService.setActive(actingUserId, id, false);
                    case ADD_RESTAURANT -> userService.addRestaurant(id, request.restaurantId());
                }
                succeeded++;
            } catch (ApiException e) {
                String email = userRepository.findById(id).map(User::getEmail).orElse("");
                failures.add(new BulkUserActionResponse.Failure(id, email, e.code().name()));
            }
        }
        return new BulkUserActionResponse(succeeded, failures);
    }
}
