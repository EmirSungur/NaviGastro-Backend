package com.navigastro.backend.service;

import com.navigastro.backend.dto.SuperAdminStatsResponse;
import com.navigastro.backend.repository.ProductRepository;
import com.navigastro.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Süper admin panelinin tepesindeki özet kartları ve "dikkat gerektirenler" sayaçları. */
@Service
@RequiredArgsConstructor
public class SuperAdminStatsService {

    private final SuperAdminRestaurantService restaurantService;
    private final SuperAdminUserService userService;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    @Transactional(readOnly = true)
    public SuperAdminStatsResponse stats() {
        return new SuperAdminStatsResponse(
                restaurantService.count(),
                restaurantService.countActive(),
                userRepository.count(),
                userRepository.countByActiveTrue(),
                productRepository.count(),
                userService.countDefaultPasswordAccounts(),
                restaurantService.countWithoutAdmin(),
                restaurantService.countWithoutSettings(),
                userRepository.countByActiveTrueAndLastLoginAtIsNull());
    }
}
