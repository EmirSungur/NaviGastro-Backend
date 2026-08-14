-- Ürün detayında tek görselin yanında ek açı/servis fotoğrafları gösterebilmek
-- için (swipe galeri). Boş dizi varsayılan — mevcut ürünler etkilenmez.
alter table products add column gallery_urls jsonb not null default '[]'::jsonb;
