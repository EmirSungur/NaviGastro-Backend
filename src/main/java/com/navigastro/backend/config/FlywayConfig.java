package com.navigastro.backend.config;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import lombok.extern.slf4j.Slf4j;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.Configuration;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;

/**
 * V3 (demo seed) kişisel veri içeriyordu ve anonimleştirildi; eski içerikle kurulmuş veritabanları da V21 ile güncellenir.
 * Bu veritabanlarında Flyway'in checksum uyuşmazlığıyla açılışı durdurmaması için yalnızca V3'ün kayıtlı eski
 * checksum'ı yenisine çekilir. Başka bir migration değiştirilirse Flyway yine hata verir.
 */
@org.springframework.context.annotation.Configuration
@Slf4j
public class FlywayConfig {

    static final String V3_VERSION = "3";
    public static final int V3_OLD_CHECKSUM = -1652503638;
    static final int V3_NEW_CHECKSUM = 2130489536;

    @Bean
    FlywayMigrationStrategy flywayMigrationStrategy() {
        return flyway -> {
            realignAnonymizedSeedChecksum(flyway);
            flyway.migrate();
        };
    }

    public static void realignAnonymizedSeedChecksum(Flyway flyway) {
        Configuration conf = flyway.getConfiguration();
        String schema = conf.getDefaultSchema();
        String table = (schema == null ? "" : quote(schema) + ".") + quote(conf.getTable());
        try (Connection c = conf.getDataSource().getConnection()) {
            if (!tableExists(c, table)) {
                return;
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "update " + table + " set checksum = ? where version = ? and checksum = ?")) {
                ps.setInt(1, V3_NEW_CHECKSUM);
                ps.setString(2, V3_VERSION);
                ps.setInt(3, V3_OLD_CHECKSUM);
                if (ps.executeUpdate() > 0) {
                    log.warn("Flyway: anonimleştirilen V3 demo seed'inin checksum'ı güncellendi");
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Flyway V3 checksum'ı güncellenemedi", e);
        }
    }

    private static boolean tableExists(Connection c, String table) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("select to_regclass(?) is not null")) {
            ps.setString(1, table);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        }
    }

    private static String quote(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }
}
