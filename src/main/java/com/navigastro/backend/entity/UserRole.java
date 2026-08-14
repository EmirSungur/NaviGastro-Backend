package com.navigastro.backend.entity;

/**
 * Platform seviyesindeki yetki. Bir restoranın yöneticisi olmakla (restaurant_admins
 * üyeliği) karıştırılmamalı: rol kullanıcının ne tür bir panele girebileceğini,
 * üyelik ise hangi restoranların verisine dokunabileceğini belirler.
 */
public enum UserRole {
    /** Restoran/işletme sahibi — yalnızca kendi restoranlarının menüsünü yönetir. */
    RESTAURANT_ADMIN,

    /** Platform sahibi/geliştirici — süper admin panelinden kullanıcıları yönetir. */
    SUPER_ADMIN;

    public String authority() {
        return "ROLE_" + name();
    }
}
