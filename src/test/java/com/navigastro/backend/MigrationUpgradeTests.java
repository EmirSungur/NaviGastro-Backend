package com.navigastro.backend;

import static org.assertj.core.api.Assertions.assertThat;

import com.navigastro.backend.config.FlywayConfig;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Migration'lar boş veritabanında sıfırdan çalışır; ayrıca dolu bir veritabanı yükseltilirken veri doğru taşınır.
 * Uygulama veritabanına dokunmamak için ayrı bir şemada çalışır.
 */
class MigrationUpgradeTests {

    private static final String SCHEMA = "mig_upgrade_test";

    private final String url = System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5434/navigastro_test");
    private final String user = System.getenv().getOrDefault("DB_USERNAME", "postgres");
    private final String password = System.getenv().getOrDefault("DB_PASSWORD", "123");

    private Flyway flyway(String target) {
        return Flyway.configure()
                .dataSource(url, user, password)
                .schemas(SCHEMA)
                .defaultSchema(SCHEMA)
                .createSchemas(true)
                .placeholders(Map.of("imageBaseUrl", "http://localhost:8080"))
                .target(target)
                .load();
    }

    private void exec(String sql) throws Exception {
        try (Connection c = DriverManager.getConnection(url, user, password);
                Statement s = c.createStatement()) {
            s.execute("set search_path to " + SCHEMA);
            s.execute(sql);
        }
    }

    private String scalar(String sql) throws Exception {
        try (Connection c = DriverManager.getConnection(url, user, password);
                Statement s = c.createStatement()) {
            s.execute("set search_path to " + SCHEMA);
            try (ResultSet rs = s.executeQuery(sql)) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    @BeforeEach
    @AfterEach
    void dropSchema() throws Exception {
        try (Connection c = DriverManager.getConnection(url, user, password);
                Statement s = c.createStatement()) {
            s.execute("drop schema if exists " + SCHEMA + " cascade");
        }
    }

    @Test
    void allMigrationsRunOnEmptyDatabase() {
        var result = flyway("latest").migrate();
        assertThat(result.success).isTrue();
        assertThat(flyway("latest").info().current().getVersion().getVersion()).isGreaterThanOrEqualTo("20");
    }

    @Test
    void v20BackfillsPrimaryCategoryFromExistingData() throws Exception {
        flyway("19").migrate();

        exec("""
                insert into restaurants (id, slug, name) values ('00000000-0000-0000-0000-0000000000a1', 'mig-test', 'Mig');
                insert into categories (id, restaurant_id, name, sort_order) values
                  ('10000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a1', '{"tr":"A"}', 0),
                  ('10000000-0000-0000-0000-00000000000b', '00000000-0000-0000-0000-0000000000a1', '{"tr":"B"}', 1),
                  ('10000000-0000-0000-0000-00000000000c', '00000000-0000-0000-0000-0000000000a1', '{"tr":"C"}', 2),
                  ('10000000-0000-0000-0000-0000000000f4', '00000000-0000-0000-0000-0000000000a1', '{"tr":"Y"}', 4),
                  ('10000000-0000-0000-0000-0000000000f5', '00000000-0000-0000-0000-0000000000a1', '{"tr":"X"}', 5);
                insert into products (id, restaurant_id, name, price) values
                  ('20000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-0000000000a1', '{"tr":"P1"}', 10),
                  ('20000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-0000000000a1', '{"tr":"P2"}', 10),
                  ('20000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-0000000000a1', '{"tr":"P3"}', 10),
                  ('20000000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-0000000000a1', '{"tr":"P4"}', 10),
                  ('20000000-0000-0000-0000-000000000008', '00000000-0000-0000-0000-0000000000a1', '{"tr":"P8"}', 10),
                  ('20000000-0000-0000-0000-000000000009', '00000000-0000-0000-0000-0000000000a1', '{"tr":"P9"}', 10);
                -- A: P1,P4 (2 ürün) | B: P1,P2,P3 (3 ürün) | C: P3 (1 ürün)
                insert into product_categories (product_id, category_id) values
                  ('20000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-00000000000a'),
                  ('20000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-00000000000b'),
                  ('20000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-00000000000b'),
                  ('20000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-00000000000b'),
                  ('20000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-00000000000c'),
                  ('20000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-00000000000a'),
                  -- eşitlik: X(sıra 5) ve Y(sıra 4) birer ürün; sırası öndeki Y kazanır
                  ('20000000-0000-0000-0000-000000000008', '10000000-0000-0000-0000-0000000000f5'),
                  ('20000000-0000-0000-0000-000000000008', '10000000-0000-0000-0000-0000000000f4');
                """);

        assertThat(flyway("latest").migrate().success).isTrue();

        String q = "select primary_category_id from products where id = '20000000-0000-0000-0000-00000000000%s'";
        // P1 (A:2, B:3) -> en çok ürünü olan B
        assertThat(scalar(q.formatted("1"))).isEqualTo("10000000-0000-0000-0000-00000000000b");
        assertThat(scalar(q.formatted("2"))).isEqualTo("10000000-0000-0000-0000-00000000000b");
        // P3 (B:3, C:1) -> B
        assertThat(scalar(q.formatted("3"))).isEqualTo("10000000-0000-0000-0000-00000000000b");
        // P4 yalnız A'da
        assertThat(scalar(q.formatted("4"))).isEqualTo("10000000-0000-0000-0000-00000000000a");
        // eşitlikte sırası önde olan kategori
        assertThat(scalar(q.formatted("8"))).isEqualTo("10000000-0000-0000-0000-0000000000f4");
        // kategorisiz ürün ana kategorisiz kalır
        assertThat(scalar(q.formatted("9"))).isNull();
        // hiçbir ürünün ana kategorisi, kendi kategorileri dışında değil
        assertThat(scalar("""
                select count(*) from products p
                where p.primary_category_id is not null
                  and not exists (select 1 from product_categories pc
                                  where pc.product_id = p.id and pc.category_id = p.primary_category_id)
                """)).isEqualTo("0");
    }

    @Test
    void v21ReplacesOldDemoAccountWithPublicDemoAccount() throws Exception {
        flyway("20").migrate();
        // Eski içerikle kurulmuş veritabanını taklit et: demo yöneticisi kişisel bir e-postayla duruyor.
        exec("update users set email = 'eski-kisisel@ornek.dev', password_hash = 'eski-hash' "
                + "where id = '162d3568-9195-4fa6-b73a-494cd82a2fa3'");

        assertThat(flyway("latest").migrate().success).isTrue();

        String q = "select %s from users where id = '162d3568-9195-4fa6-b73a-494cd82a2fa3'";
        assertThat(scalar(q.formatted("email"))).isEqualTo("demo@navigastro.dev");
        assertThat(new BCryptPasswordEncoder().matches("demo1234", scalar(q.formatted("password_hash")))).isTrue();
        assertThat(scalar("select count(*) from users where email = 'eski-kisisel@ornek.dev'")).isEqualTo("0");
    }

    @Test
    void oldV3ChecksumIsRealignedSoValidationPasses() throws Exception {
        flyway("latest").migrate();
        exec("update flyway_schema_history set checksum = " + FlywayConfig.V3_OLD_CHECKSUM + " where version = '3'");
        assertThat(flyway("latest").validateWithResult().validationSuccessful).isFalse();

        FlywayConfig.realignAnonymizedSeedChecksum(flyway("latest"));

        assertThat(flyway("latest").validateWithResult().validationSuccessful).isTrue();
    }

    @Test
    void deletingPrimaryCategoryClearsItInsteadOfFailing() throws Exception {
        flyway("latest").migrate();
        exec("""
                insert into restaurants (id, slug, name) values ('00000000-0000-0000-0000-0000000000a2', 'mig-test-2', 'Mig2');
                insert into categories (id, restaurant_id, name) values
                  ('10000000-0000-0000-0000-0000000000d1', '00000000-0000-0000-0000-0000000000a2', '{"tr":"D"}');
                insert into products (id, restaurant_id, name, price, primary_category_id) values
                  ('20000000-0000-0000-0000-0000000000d1', '00000000-0000-0000-0000-0000000000a2', '{"tr":"P"}', 5,
                   '10000000-0000-0000-0000-0000000000d1');
                delete from categories where id = '10000000-0000-0000-0000-0000000000d1';
                """);
        assertThat(scalar("select primary_category_id from products where id = '20000000-0000-0000-0000-0000000000d1'"))
                .isNull();
    }
}
