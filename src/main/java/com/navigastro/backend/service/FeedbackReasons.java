package com.navigastro.backend.service;

import com.navigastro.backend.dto.FeedbackReasonItem;
import com.navigastro.backend.exception.BadRequestException;
import com.navigastro.backend.exception.ErrorCode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Müşteri değerlendirme formundaki "Neyi daha iyi yapabilirdik?" sebepleri. Yönetici özelleştirmediyse (ayarda null)
 * varsayılan altı sebep kullanılır. Ayarlarda JSON olarak, her öğe {id, tr, en, ru, de} düz metin alanlarıyla saklanır.
 */
public final class FeedbackReasons {

    static final int MAX_ITEMS = 12;
    static final int MAX_TEXT = 60;
    private static final List<String> LANGS = List.of("tr", "en", "ru", "de");

    private static final List<FeedbackReasonItem> DEFAULTS = List.of(
            item("cold_food", "Yemek soğuktu", "Food was cold", "Еда была холодной", "Essen war kalt"),
            item("slow_service", "Servis yavaştı", "Service was slow", "Медленное обслуживание", "Service war langsam"),
            item("indifferent_staff", "Personel ilgisizdi", "Staff seemed indifferent", "Равнодушный персонал", "Personal wirkte desinteressiert"),
            item("wrong_order", "Sipariş hatalıydı", "Order was wrong", "Ошибка в заказе", "Bestellung war falsch"),
            item("cleanliness", "Temizlik yetersizdi", "Cleanliness was lacking", "Недостаточная чистота", "Sauberkeit mangelhaft"),
            item("price", "Fiyat yüksekti", "Price was too high", "Высокая цена", "Preis war zu hoch"));

    private FeedbackReasons() {}

    private static FeedbackReasonItem item(String id, String tr, String en, String ru, String de) {
        Map<String, String> name = new LinkedHashMap<>();
        name.put("tr", tr);
        name.put("en", en);
        name.put("ru", ru);
        name.put("de", de);
        return new FeedbackReasonItem(id, name);
    }

    /** Ayarda saklanan listeyi (null = özelleştirilmemiş) müşteriye/yöneticiye gösterilecek listeye çevirir. */
    public static List<FeedbackReasonItem> resolve(List<Map<String, String>> stored) {
        if (stored == null) {
            return DEFAULTS;
        }
        List<FeedbackReasonItem> out = new ArrayList<>();
        for (Map<String, String> m : stored) {
            Map<String, String> name = new LinkedHashMap<>();
            for (String lang : LANGS) {
                String v = m.get(lang);
                if (v != null && !v.isBlank()) {
                    name.put(lang, v);
                }
            }
            out.add(new FeedbackReasonItem(m.get("id"), name));
        }
        return out;
    }

    /** Yöneticinin gönderdiği listeyi doğrular ve saklanacak biçime çevirir (null = varsayılana dön). */
    public static List<Map<String, String>> toStored(List<FeedbackReasonItem> items) {
        if (items == null) {
            return null;
        }
        if (items.size() > MAX_ITEMS) {
            throw new BadRequestException(ErrorCode.FEEDBACK_REASON_INVALID, "En fazla " + MAX_ITEMS + " sebep eklenebilir");
        }
        List<Map<String, String>> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (FeedbackReasonItem it : items) {
            Map<String, String> name = it.name() == null ? Map.of() : it.name();
            String tr = name.get("tr") == null ? "" : name.get("tr").trim();
            if (tr.isEmpty()) {
                throw new BadRequestException(ErrorCode.FEEDBACK_REASON_INVALID, "Her sebebin Türkçe metni gerekli");
            }
            String id = it.id() == null || it.id().isBlank() ? UUID.randomUUID().toString().substring(0, 8) : it.id().trim();
            if (!seen.add(id)) {
                id = UUID.randomUUID().toString().substring(0, 8);
                seen.add(id);
            }
            Map<String, String> stored = new LinkedHashMap<>();
            stored.put("id", id);
            for (String lang : LANGS) {
                String v = name.get(lang) == null ? "" : name.get(lang).trim();
                if (v.length() > MAX_TEXT) {
                    throw new BadRequestException(ErrorCode.FEEDBACK_REASON_INVALID, "Sebep metni en fazla " + MAX_TEXT + " karakter olabilir");
                }
                if (!v.isEmpty()) {
                    stored.put(lang, v);
                }
            }
            out.add(stored);
        }
        return out;
    }
}
