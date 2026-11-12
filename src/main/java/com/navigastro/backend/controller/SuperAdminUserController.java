package com.navigastro.backend.controller;

import com.navigastro.backend.dto.BulkUserActionRequest;
import com.navigastro.backend.dto.BulkUserActionResponse;
import com.navigastro.backend.dto.OnboardingRequest;
import com.navigastro.backend.dto.OnboardingResponse;
import com.navigastro.backend.dto.PageResponse;
import com.navigastro.backend.dto.SlugSuggestionResponse;
import com.navigastro.backend.dto.SuperAdminActiveRequest;
import com.navigastro.backend.dto.SuperAdminRestaurantAdminsRequest;
import com.navigastro.backend.dto.SuperAdminRestaurantRequest;
import com.navigastro.backend.dto.SuperAdminRestaurantResponse;
import com.navigastro.backend.dto.SuperAdminStatsResponse;
import com.navigastro.backend.dto.SuperAdminUserRequest;
import com.navigastro.backend.dto.SuperAdminUserResponse;
import com.navigastro.backend.dto.UserRef;
import com.navigastro.backend.entity.UserRole;
import com.navigastro.backend.security.CurrentUser;
import com.navigastro.backend.service.RestaurantBackupService;
import com.navigastro.backend.service.SuperAdminBulkService;
import com.navigastro.backend.service.SuperAdminOnboardingService;
import com.navigastro.backend.service.SuperAdminRestaurantService;
import com.navigastro.backend.service.SuperAdminStatsService;
import com.navigastro.backend.service.SuperAdminUserService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/** Tüm /api/superadmin/** yolları SecurityConfig'te SUPER_ADMIN rolüne kısıtlıdır. */
@RestController
@RequestMapping("/api/superadmin")
@RequiredArgsConstructor
public class SuperAdminUserController {

    private final SuperAdminUserService superAdminUserService;
    private final SuperAdminRestaurantService superAdminRestaurantService;
    private final SuperAdminStatsService superAdminStatsService;
    private final SuperAdminOnboardingService superAdminOnboardingService;
    private final SuperAdminBulkService superAdminBulkService;
    private final RestaurantBackupService restaurantBackupService;

    @GetMapping("/stats")
    public SuperAdminStatsResponse stats() {
        return superAdminStatsService.stats();
    }

    /** flag: defaultPassword | neverLoggedIn ("dikkat gerektirenler" şeridinden gelen filtreler). */
    @GetMapping("/users")
    public PageResponse<SuperAdminUserResponse> listUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) UUID restaurantId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String flag,
            @RequestParam(defaultValue = "createdAt") String sort,
            @RequestParam(defaultValue = "asc") String dir) {
        return superAdminUserService.list(
                page, size, q, role, restaurantId, status, flag, sort, "desc".equalsIgnoreCase(dir));
    }

    /** Yönetici atama listesi için tüm kullanıcıların kısa bilgisi. */
    @GetMapping("/users/options")
    public List<UserRef> userOptions() {
        return superAdminUserService.options();
    }

    @PostMapping("/users")
    public SuperAdminUserResponse createUser(@Valid @RequestBody SuperAdminUserRequest request) {
        return superAdminUserService.create(request);
    }

    /** Birden fazla kullanıcıya aynı işlem (etkinleştir / devre dışı bırak / restorana ekle); her biri ayrı denenir. */
    @PostMapping("/users/bulk")
    public BulkUserActionResponse bulk(Authentication authentication, @Valid @RequestBody BulkUserActionRequest request) {
        return superAdminBulkService.apply(CurrentUser.id(authentication), request);
    }

    @PutMapping("/users/{userId}")
    public SuperAdminUserResponse updateUser(
            Authentication authentication,
            @PathVariable UUID userId,
            @Valid @RequestBody SuperAdminUserRequest request) {
        return superAdminUserService.update(CurrentUser.id(authentication), userId, request);
    }

    @PutMapping("/users/{userId}/active")
    public SuperAdminUserResponse setUserActive(
            Authentication authentication, @PathVariable UUID userId, @RequestBody SuperAdminActiveRequest request) {
        return superAdminUserService.setActive(CurrentUser.id(authentication), userId, request.active());
    }

    @DeleteMapping("/users/{userId}")
    public void deleteUser(Authentication authentication, @PathVariable UUID userId) {
        superAdminUserService.delete(CurrentUser.id(authentication), userId);
    }

    /** Yeni müşteri: restoran + yönetici + atama tek adımda (biri başarısızsa hiçbiri oluşmaz). */
    @PostMapping("/onboarding")
    public OnboardingResponse onboard(@Valid @RequestBody OnboardingRequest request) {
        return superAdminOnboardingService.onboard(request);
    }

    /** Restoran listesi (yöneticiler, ürün sayısı, menü token'ı ile); kullanıcıya restoran atarken seçim listesi de buradan gelir. */
    @GetMapping("/restaurants")
    public List<SuperAdminRestaurantResponse> listRestaurants() {
        return superAdminRestaurantService.list();
    }

    /** Restoran adından okunur, boş bir adres önerir (yeni müşteri/restoran formunda canlı gösterilir). */
    @GetMapping("/restaurants/slug-suggestion")
    public SlugSuggestionResponse suggestSlug(@RequestParam String name) {
        return new SlugSuggestionResponse(superAdminRestaurantService.suggestSlug(name));
    }

    @PostMapping("/restaurants")
    public SuperAdminRestaurantResponse createRestaurant(@Valid @RequestBody SuperAdminRestaurantRequest request) {
        return superAdminRestaurantService.create(request);
    }

    @PutMapping("/restaurants/{restaurantId}")
    public SuperAdminRestaurantResponse updateRestaurant(
            @PathVariable UUID restaurantId, @Valid @RequestBody SuperAdminRestaurantRequest request) {
        return superAdminRestaurantService.update(restaurantId, request);
    }

    @PutMapping("/restaurants/{restaurantId}/active")
    public SuperAdminRestaurantResponse setRestaurantActive(
            @PathVariable UUID restaurantId, @RequestBody SuperAdminActiveRequest request) {
        return superAdminRestaurantService.setActive(restaurantId, request.active());
    }

    @PutMapping("/restaurants/{restaurantId}/admins")
    public SuperAdminRestaurantResponse setRestaurantAdmins(
            @PathVariable UUID restaurantId, @Valid @RequestBody SuperAdminRestaurantAdminsRequest request) {
        return superAdminRestaurantService.setAdmins(restaurantId, request.userIds());
    }

    /** Menü yedeği: ayarlar, kategoriler, ürünler, alerjenler, etiketler ve görseller tek ZIP olarak iner. */
    @GetMapping("/restaurants/{restaurantId}/backup")
    public ResponseEntity<StreamingResponseBody> backupRestaurant(@PathVariable UUID restaurantId) {
        RestaurantBackupService.Prepared prepared = restaurantBackupService.prepare(restaurantId);
        String filename = prepared.slug() + "-yedek-" + LocalDate.now() + ".zip";
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .contentType(MediaType.parseMediaType("application/zip"))
                .body(out -> restaurantBackupService.write(prepared, out));
    }

    @DeleteMapping("/restaurants/{restaurantId}")
    public void deleteRestaurant(@PathVariable UUID restaurantId, @RequestParam("confirm") String confirmSlug) {
        superAdminRestaurantService.delete(restaurantId, confirmSlug);
    }
}
