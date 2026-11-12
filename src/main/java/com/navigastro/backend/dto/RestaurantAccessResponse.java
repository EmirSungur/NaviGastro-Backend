package com.navigastro.backend.dto;

import com.navigastro.backend.entity.Restaurant;
import java.util.UUID;

/**
 * Admin panelinin bir restoranı açarken kullandığı erişim bilgisi.
 *
 * @param superAdminView kullanıcı bu restoranın yöneticisi değil, süper admin olduğu
 *     için görüntülüyor. Panel bu durumda düzenlemeyi varsayılan olarak kapalı tutar.
 * @param superAdmin kullanıcı süper admin (restoranın yöneticisi olsa bile). Panel bu durumda üstte
 *     "süper admin olarak girdin" şeridini ve süper admin ekranına dönüş düğmesini gösterir.
 */
public record RestaurantAccessResponse(UUID id, String slug, String name, boolean superAdminView, boolean superAdmin) {

    public static RestaurantAccessResponse from(Restaurant restaurant, boolean superAdminView, boolean superAdmin) {
        return new RestaurantAccessResponse(
                restaurant.getId(), restaurant.getSlug(), restaurant.getName(), superAdminView, superAdmin);
    }
}
