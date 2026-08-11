-- NaviGastro — başlangıç şeması (Supabase'den bağımsız, standart PostgreSQL).
--
-- Bu script, projenin eski supabase/migrations/0001_schema.sql dosyasından türetilmiştir.
-- Supabase'e özgü kısımlar çıkarılmıştır: auth.users, Row Level Security politikaları,
-- storage.objects politikaları ve security definer RPC fonksiyonları (get_public_menu,
-- reorder_products, reorder_categories, get_email_by_username, is_admin_of). Bunların
-- karşılığı artık Spring Boot backend'inin service katmanında (tenant yetki kontrolü,
-- menü birleştirme, sıralama) Java kodu olarak uygulanır.

create extension if not exists pgcrypto;

-- =========================================================
-- 1. Kullanıcılar (Supabase auth.users'ın yerini alır)
-- =========================================================
create table users (
  id uuid primary key default gen_random_uuid(),
  email text not null unique,
  username text unique,
  password_hash text not null,
  created_at timestamptz not null default now(),
  constraint users_username_format check (username is null or username ~ '^[a-zA-Z0-9_.]{3,32}$')
);

-- =========================================================
-- 2. Restoranlar + restoran admin üyelikleri (multi-tenant)
-- =========================================================
create table restaurants (
  id uuid primary key default gen_random_uuid(),
  slug text unique not null,
  name text not null,
  created_at timestamptz not null default now()
);

-- Slug, restoran adından tamamen bağımsızdır: her yeni restoran oluşturulduğunda
-- rastgele "xxxx-xxxx" (küçük harf + rakam) bir slug otomatik atanır. İstenirse
-- insert sırasında slug açıkça verilerek bu varsayılan geçersiz kılınabilir.
create function generate_restaurant_slug()
returns text
language plpgsql
as $$
declare
  chars text := 'abcdefghijklmnopqrstuvwxyz0123456789';
  candidate text;
  i int;
  attempt int := 0;
begin
  loop
    candidate := '';
    for i in 1..8 loop
      candidate := candidate || substr(chars, floor(random() * length(chars))::int + 1, 1);
    end loop;
    candidate := substr(candidate, 1, 4) || '-' || substr(candidate, 5, 4);
    attempt := attempt + 1;
    exit when attempt > 20 or not exists (select 1 from restaurants where slug = candidate);
  end loop;
  return candidate;
end;
$$;

alter table restaurants alter column slug set default generate_restaurant_slug();

create table restaurant_admins (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references users(id) on delete cascade,
  restaurant_id uuid not null references restaurants(id) on delete cascade,
  constraint restaurant_admins_user_restaurant_unique unique (user_id, restaurant_id)
);

create index restaurant_admins_restaurant_idx on restaurant_admins (restaurant_id);

-- =========================================================
-- 3. Restoran ayarları (her restoranın tek bir settings satırı olur)
-- =========================================================
create table settings (
  id integer generated always as identity primary key,
  restaurant_id uuid not null references restaurants(id),
  name text not null default 'Restoran',
  logo_url text,
  show_logo_in_menu boolean not null default true,
  cover_image_url text,
  cover_images jsonb not null default '[]'::jsonb,
  cover_slide_seconds integer not null default 5,
  splash_duration_ms integer not null default 800,
  currency text not null default 'TRY',
  default_language text not null default 'tr',
  qr_token text not null default gen_random_uuid()::text,
  theme text not null default 'emerald',
  theme_custom_color text,
  menu_bg_color text,
  menu_bg_image_url text,
  name_font text not null default 'default',
  apply_font_everywhere boolean not null default false,
  category_cards boolean not null default false,
  google_review_url text,
  instagram_url text,
  tiktok_url text,
  x_url text,
  facebook_url text,
  contact_phone text,
  contact_phone_2 text,
  contact_address text,
  location_url text,
  updated_at timestamptz not null default now(),
  constraint settings_restaurant_id_unique unique (restaurant_id),
  constraint settings_default_language_valid check (default_language in ('tr', 'en', 'ru', 'de')),
  constraint settings_currency_valid check (currency in ('TRY', 'USD', 'EUR', 'GBP')),
  constraint settings_theme_valid
    check (theme in ('emerald', 'gold', 'sapphire', 'ruby', 'cyberpunk', 'matrix', 'custom')),
  constraint settings_theme_custom_color_format
    check (theme_custom_color is null or theme_custom_color ~ '^#[0-9a-fA-F]{6}$'),
  constraint settings_menu_bg_color_format
    check (menu_bg_color is null or menu_bg_color ~ '^#[0-9a-fA-F]{6}$'),
  constraint settings_name_length check (char_length(name) <= 150),
  constraint settings_logo_url_length check (logo_url is null or char_length(logo_url) <= 2048),
  constraint settings_cover_image_url_length
    check (cover_image_url is null or char_length(cover_image_url) <= 2048),
  constraint settings_cover_slide_seconds_valid check (cover_slide_seconds between 2 and 20),
  constraint settings_splash_duration_ms_valid check (splash_duration_ms between 300 and 5000)
);

create function set_updated_at()
returns trigger
language plpgsql
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

create trigger settings_set_updated_at
before update on settings
for each row execute function set_updated_at();

-- =========================================================
-- 4. Ortak yardımcı fonksiyon: jsonb değerlerinde karakter üst sınırı
-- =========================================================
create function jsonb_values_within_length(data jsonb, max_len int)
returns boolean
language sql
immutable
as $$
  select coalesce(bool_and(char_length(value) <= max_len), true)
  from jsonb_each_text(data);
$$;

-- =========================================================
-- 5. Kategoriler
-- =========================================================
create table categories (
  id uuid primary key default gen_random_uuid(),
  restaurant_id uuid not null references restaurants(id),
  name jsonb not null,
  image_url text,
  sort_order int not null default 0,
  is_active boolean not null default true,
  created_at timestamptz not null default now(),
  constraint categories_id_restaurant_unique unique (id, restaurant_id),
  constraint categories_sort_order_nonnegative check (sort_order >= 0),
  constraint categories_name_length check (jsonb_values_within_length(name, 150)),
  constraint categories_image_url_length check (image_url is null or char_length(image_url) <= 2048)
);

create index categories_restaurant_sort_idx on categories (restaurant_id, sort_order);

-- =========================================================
-- 6. Alerjenler
-- =========================================================
create table allergens (
  id uuid primary key default gen_random_uuid(),
  restaurant_id uuid not null references restaurants(id),
  name jsonb not null,
  color text not null default '#ef4444',
  sort_order int not null default 0,
  created_at timestamptz not null default now(),
  constraint allergens_id_restaurant_unique unique (id, restaurant_id),
  constraint allergens_color_valid check (color ~ '^#[0-9A-Fa-f]{6}$'),
  constraint allergens_name_length check (jsonb_values_within_length(name, 100))
);

create index allergens_restaurant_sort_idx on allergens (restaurant_id, sort_order);

-- =========================================================
-- 7. Etiketler (tags) — her restoran kendi ürün etiketlerini oluşturur;
-- istediği etiketi menüde "hızlı filtre" olarak da işaretleyebilir.
-- =========================================================
create table tags (
  id uuid primary key default gen_random_uuid(),
  restaurant_id uuid not null references restaurants(id),
  name jsonb not null,
  emoji text not null default '🏷️',
  color text not null default '#64748b',
  is_quick_filter boolean not null default false,
  sort_order int not null default 0,
  created_at timestamptz not null default now(),
  constraint tags_id_restaurant_unique unique (id, restaurant_id),
  constraint tags_color_valid check (color ~ '^#[0-9A-Fa-f]{6}$'),
  constraint tags_name_length check (jsonb_values_within_length(name, 100)),
  constraint tags_emoji_length check (char_length(emoji) <= 8)
);

create index tags_restaurant_sort_idx on tags (restaurant_id, sort_order);

-- =========================================================
-- 8. Ürünler
-- =========================================================
create table products (
  id uuid primary key default gen_random_uuid(),
  restaurant_id uuid not null references restaurants(id),
  category_id uuid references categories(id) on delete set null,
  name jsonb not null,
  description jsonb,
  ingredients jsonb,
  price numeric(10,2) not null default 0,
  discount_price numeric(10,2),
  image_url text,
  calories integer,
  protein_g numeric(6,1),
  carbs_g numeric(6,1),
  fat_g numeric(6,1),
  is_active boolean not null default true,
  sort_order int not null default 0,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint products_id_restaurant_unique unique (id, restaurant_id),
  constraint products_category_same_restaurant
    foreign key (category_id, restaurant_id) references categories (id, restaurant_id),
  constraint products_price_nonnegative check (price >= 0),
  constraint products_discount_price_valid check (discount_price is null or (discount_price >= 0 and discount_price < price)),
  constraint products_sort_order_nonnegative check (sort_order >= 0),
  constraint products_name_length check (jsonb_values_within_length(name, 150)),
  constraint products_description_length
    check (description is null or jsonb_values_within_length(description, 1000)),
  constraint products_ingredients_length
    check (ingredients is null or jsonb_values_within_length(ingredients, 1000)),
  constraint products_image_url_length check (image_url is null or char_length(image_url) <= 2048),
  constraint products_calories_valid check (calories is null or calories between 0 and 9999),
  constraint products_protein_g_valid check (protein_g is null or protein_g >= 0),
  constraint products_carbs_g_valid check (carbs_g is null or carbs_g >= 0),
  constraint products_fat_g_valid check (fat_g is null or fat_g >= 0)
);

create index products_restaurant_category_sort_idx on products (restaurant_id, category_id, sort_order);
create index products_public_menu_idx on products (restaurant_id, category_id, sort_order) where is_active = true;

create trigger products_set_updated_at
before update on products
for each row execute function set_updated_at();

-- =========================================================
-- 9. Ürün-alerjen ve ürün-etiket ilişkileri (many-to-many)
--
-- Not: eski Supabase şemasında bu ilişkiler hem products.allergen_ids/tag_ids
-- uuid[] kolonlarında hem de bu junction tablolarda, aralarında bir trigger ile
-- tutuluyordu (frontend doğrudan Postgres'e bağlandığı için gerekliydi). Artık
-- frontend backend'e, backend de bu junction tablolara JPA @ManyToMany ile
-- eriştiği için array kolonlar ve senkron trigger'lar kaldırıldı; restoranlar
-- arası tutarlılık kontrolü (bir ürüne başka restorana ait alerjen/etiket
-- eklenememesi) artık ProductService'te uygulanıyor.
-- =========================================================
create table product_allergens (
  product_id uuid not null references products(id) on delete cascade,
  allergen_id uuid not null references allergens(id) on delete cascade,
  primary key (product_id, allergen_id)
);

create table product_tags (
  product_id uuid not null references products(id) on delete cascade,
  tag_id uuid not null references tags(id) on delete cascade,
  primary key (product_id, tag_id)
);
