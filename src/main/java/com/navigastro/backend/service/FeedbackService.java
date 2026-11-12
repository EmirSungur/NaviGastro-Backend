package com.navigastro.backend.service;

import com.navigastro.backend.dto.FeedbackReasonItem;
import com.navigastro.backend.dto.FeedbackRequest;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.entity.Settings;
import com.navigastro.backend.entity.StaffMember;
import com.navigastro.backend.exception.BadRequestException;
import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.exception.ForbiddenException;
import com.navigastro.backend.exception.NotFoundException;
import com.navigastro.backend.repository.RestaurantRepository;
import com.navigastro.backend.repository.SettingsRepository;
import com.navigastro.backend.repository.StaffMemberRepository;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.ZonedDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Müşteri değerlendirmesini doğrular ve restoranın değerlendirme e-postasına gönderir.
 * Değerlendirme veritabanına YAZILMAZ; yalnızca e-posta olarak iletilir.
 */
@Service
@RequiredArgsConstructor
public class FeedbackService {

    /** Bu puan ve altı "olumsuz" sayılır: sebep yazmak zorunlu olur ve e-posta konusu uyarı taşır. */
    static final int LOW_RATING_MAX = 2;

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");

    private final RestaurantRepository restaurantRepository;
    private final SettingsRepository settingsRepository;
    private final StaffMemberRepository staffRepository;
    private final FeedbackMailService mailService;
    private final FeedbackRateLimiter rateLimiter;

    public void submit(String slug, String token, String clientId, FeedbackRequest request) {
        Restaurant restaurant = restaurantRepository
                .findBySlug(slug)
                .filter(Restaurant::isActive)
                .orElseThrow(() -> new NotFoundException(ErrorCode.RESTAURANT_NOT_FOUND, "Restoran bulunamadı: " + slug));
        Settings settings = settingsRepository
                .findByRestaurantId(restaurant.getId())
                .orElseThrow(() -> new BadRequestException(ErrorCode.FEEDBACK_DISABLED, "Değerlendirme kapalı"));

        if (settings.getQrToken() != null && !settings.getQrToken().equals(token)) {
            throw new ForbiddenException(ErrorCode.FEEDBACK_INVALID_TOKEN, "QR kod geçersiz");
        }
        String to = settings.getFeedbackEmail();
        if (!Boolean.TRUE.equals(settings.getFeedbackByEmail()) || to == null || to.isBlank()) {
            throw new BadRequestException(ErrorCode.FEEDBACK_DISABLED, "Bu restoran e-posta ile değerlendirme almıyor");
        }

        rateLimiter.check(slug, clientId);

        List<StaffMember> staff = staffRepository.findByRestaurantIdOrderBySortOrderAsc(restaurant.getId());
        StaffMember chosen = null;
        if (request.staffId() != null) {
            chosen = staff.stream()
                    .filter(s -> s.getId().equals(request.staffId()))
                    .findFirst()
                    .orElseThrow(() -> new NotFoundException(ErrorCode.STAFF_NOT_FOUND, "Personel bulunamadı"));
        } else if (!staff.isEmpty()) {
            throw new BadRequestException(ErrorCode.FEEDBACK_STAFF_REQUIRED, "Lütfen sizinle ilgilenen personeli seçin");
        }

        int lowest = Math.min(request.serviceRating(), Math.min(request.foodRating(), request.speedRating()));
        String comment = request.comment() == null ? "" : request.comment().trim();
        boolean low = lowest <= LOW_RATING_MAX;
        List<String> reasons = reasonLabels(settings, request.reasons());
        if (low && comment.isEmpty() && reasons.isEmpty()) {
            throw new BadRequestException(ErrorCode.FEEDBACK_REASON_REQUIRED, "2 yıldız ve altı için sebep yazmanız gerekir");
        }

        String settingsName = settings.getName() == null || settings.getName().isBlank() ? restaurant.getName() : settings.getName();
        mailService.send(to.trim(), subject(settingsName, request, low), body(settingsName, request, chosen, comment, reasons, low));
    }

    /** Müşterinin seçtiği sebep kimliklerini restoranın güncel listesine göre Türkçe metne çevirir; bilinmeyen kimlik reddedilir. */
    private static List<String> reasonLabels(Settings settings, List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<FeedbackReasonItem> available = FeedbackReasons.resolve(settings.getFeedbackReasons());
        return ids.stream()
                .distinct()
                .map(id -> available.stream()
                        .filter(a -> id.equals(a.id()))
                        .findFirst()
                        .orElseThrow(() -> new BadRequestException(ErrorCode.FEEDBACK_REASON_INVALID, "Geçersiz sebep: " + id)))
                .map(a -> a.name().get("tr"))
                .toList();
    }

    private static String subject(String restaurantName, FeedbackRequest r, boolean low) {
        double avg = (r.serviceRating() + r.foodRating() + r.speedRating()) / 3.0;
        return "%s[%s] Yeni değerlendirme: Masa %s (%.1f/5)"
                .formatted(low ? "⚠ " : "", oneLine(restaurantName), oneLine(r.tableNumber()), avg);
    }

    private static String body(
            String restaurantName, FeedbackRequest r, StaffMember staff, String comment, List<String> reasons, boolean low) {
        StringBuilder sb = new StringBuilder();
        sb.append(restaurantName).append(" için yeni bir müşteri değerlendirmesi geldi.\n\n");
        sb.append("Masa: ").append(r.tableNumber()).append('\n');
        sb.append("İlgilenen personel: ").append(staff != null ? staff.getFullName() : "-").append("\n\n");
        sb.append("Hizmet kalitesi : ").append(stars(r.serviceRating())).append('\n');
        sb.append("Yemek kalitesi  : ").append(stars(r.foodRating())).append('\n');
        sb.append("Hizmet hızı     : ").append(stars(r.speedRating())).append("\n\n");
        if (!reasons.isEmpty()) {
            sb.append("Seçilen sebepler: ")
                    .append(String.join(", ", reasons))
                    .append("\n\n");
        }
        if (!comment.isEmpty()) {
            sb.append(low ? "Müşterinin sebebi:\n" : "Müşterinin notu:\n").append(comment).append("\n\n");
        }
        sb.append("Gönderim zamanı: ").append(ZonedDateTime.now(ZONE).format(TIME)).append('\n');
        sb.append("\nBu değerlendirme veritabanında saklanmaz; yalnızca bu e-postayla iletilir.\n");
        return sb.toString();
    }

    private static String stars(int n) {
        return "★".repeat(n) + "☆".repeat(5 - n) + " (" + n + "/5)";
    }

    /** E-posta başlığına satır sonu sokulamasın (başlık enjeksiyonu). */
    private static String oneLine(String s) {
        return s == null ? "" : s.replaceAll("[\\r\\n]+", " ").trim();
    }
}
