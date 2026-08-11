package com.navigastro.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Bir kullanıcının bir restoranın admini olduğunu belirten üyelik kaydı
 * (restoran ↔ admin çoktan çoğa ilişkisi). Yetki kontrolü servis katmanında
 * bu tablo üzerinden yapılır — eski Supabase şemasındaki is_admin_of() RLS
 * fonksiyonunun karşılığıdır.
 */
@Entity
@Table(
        name = "restaurant_admins",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "restaurant_id"}))
@Getter
@Setter
@NoArgsConstructor
public class RestaurantAdmin {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "restaurant_id", nullable = false)
    private UUID restaurantId;
}
