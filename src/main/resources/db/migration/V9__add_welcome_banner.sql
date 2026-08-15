-- QR okutulup menüye ilk girildiğinde gösterilen, kapatılabilir tam ekran karşılama banner'ı.
-- Kayan kapak banner'ından (cover_images) ayrı, bağımsız bir görsel listesi ve kayma süresi.
alter table settings add column welcome_images jsonb not null default '[]'::jsonb;
alter table settings add column welcome_slide_seconds integer not null default 5;
alter table settings add constraint settings_welcome_slide_seconds_valid check (welcome_slide_seconds between 2 and 20);
