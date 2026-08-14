package com.navigastro.backend.dto;

import com.navigastro.backend.entity.Restaurant;
import java.util.UUID;

/**
 * Admin panelinin bir restoranı açarken kullandığı erişim bilgisi.
 *
 * @param superAdminView kullanıcı bu restoranın yöneticisi değil, süper admin olduğu
 *     için görüntülüyor. Panel bu durumda uyarı bandı gösterir ve düzenlemeyi
 *     varsayılan olarak kapalı tutar.
 */
public record RestaurantAccessResponse(UUID id, String slug, String name, boolean superAdminView) {

    public static RestaurantAccessResponse from(Restaurant restaurant, boolean superAdminView) {
        return new RestaurantAccessResponse(
                restaurant.getId(), restaurant.getSlug(), restaurant.getName(), superAdminView);
    }
}
