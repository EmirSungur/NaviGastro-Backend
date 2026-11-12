package com.navigastro.backend.entity;

/** Platform yetkisi; restoran üyeliğinden (restaurant_admins) ayrıdır: rol hangi panele, üyelik hangi restoranların verisine erişileceğini belirler. */
public enum UserRole {
    RESTAURANT_ADMIN,

    SUPER_ADMIN;

    public String authority() {
        return "ROLE_" + name();
    }
}
