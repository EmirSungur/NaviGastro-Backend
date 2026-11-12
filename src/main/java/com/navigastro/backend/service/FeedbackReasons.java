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

/** Değerlendirme sebepleri; her biri bir puana bağlı (service/food/speed). Ayarda null = varsayılanlar. */
public final class FeedbackReasons {

    static final int MAX_ITEMS = 12;
    static final int MAX_TEXT = 60;
    public static final String SERVICE = "service";
    public static final String FOOD = "food";
    public static final String SPEED = "speed";
    private static final Set<String> CATEGORIES = Set.of(SERVICE, FOOD, SPEED);
    private static final List<String> LANGS = List.of("tr", "en", "ru", "de");

    private static final List<FeedbackReasonItem> DEFAULTS = List.of(
            item("indifferent_staff", SERVICE, "Personel ilgisizdi", "Staff seemed indifferent", "Равнодушный персонал", "Personal wirkte desinteressiert"),
            item("rude_staff", SERVICE, "Personel kaba davrandı", "Staff was rude", "Грубый персонал", "Personal war unhöflich"),
            item("wrong_order", SERVICE, "Sipariş hatalıydı", "Order was wrong", "Ошибка в заказе", "Bestellung war falsch"),
            item("cleanliness", SERVICE, "Temizlik yetersizdi", "Cleanliness was lacking", "Недостаточная чистота", "Sauberkeit mangelhaft"),
            item("cold_food", FOOD, "Yemek soğuktu", "Food was cold", "Еда была холодной", "Essen war kalt"),
            item("bad_taste", FOOD, "Lezzet beklentimin altındaydı", "Taste was below expectations", "Вкус не оправдал ожиданий", "Geschmack war enttäuschend"),
            item("small_portion", FOOD, "Porsiyon küçüktü", "Portion was small", "Маленькая порция", "Portion war klein"),
            item("price", FOOD, "Fiyat yüksekti", "Price was too high", "Высокая цена", "Preis war zu hoch"),
            item("slow_service", SPEED, "Servis yavaştı", "Service was slow", "Медленное обслуживание", "Service war langsam"),
            item("late_order", SPEED, "Sipariş geç geldi", "Order took too long", "Заказ принесли поздно", "Bestellung kam zu spät"),
            item("late_bill", SPEED, "Hesap geç geldi", "Bill took too long", "Счёт принесли поздно", "Rechnung kam zu spät"));

    /** Kategorisi kaydedilmemiş eski öğeler için varsayılan kategori. */
    private static final Map<String, String> DEFAULT_CATEGORY_BY_ID = defaultsById();

    private FeedbackReasons() {}

    private static FeedbackReasonItem item(String id, String category, String tr, String en, String ru, String de) {
        Map<String, String> name = new LinkedHashMap<>();
        name.put("tr", tr);
        name.put("en", en);
        name.put("ru", ru);
        name.put("de", de);
        return new FeedbackReasonItem(id, name, category);
    }

    private static Map<String, String> defaultsById() {
        Map<String, String> m = new LinkedHashMap<>();
        for (FeedbackReasonItem d : DEFAULTS) {
            m.put(d.id(), d.category());
        }
        m.putIfAbsent("slow_service", SPEED);
        return m;
    }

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
            String category = m.get("category");
            if (category == null || !CATEGORIES.contains(category)) {
                category = DEFAULT_CATEGORY_BY_ID.getOrDefault(m.get("id"), SERVICE);
            }
            out.add(new FeedbackReasonItem(m.get("id"), name, category));
        }
        return out;
    }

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
            String category = it.category() == null || it.category().isBlank() ? SERVICE : it.category().trim();
            if (!CATEGORIES.contains(category)) {
                throw new BadRequestException(ErrorCode.FEEDBACK_REASON_INVALID, "Geçersiz sebep grubu: " + category);
            }
            String id = it.id() == null || it.id().isBlank() ? UUID.randomUUID().toString().substring(0, 8) : it.id().trim();
            if (!seen.add(id)) {
                id = UUID.randomUUID().toString().substring(0, 8);
                seen.add(id);
            }
            Map<String, String> stored = new LinkedHashMap<>();
            stored.put("id", id);
            stored.put("category", category);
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
