-- Müşteri değerlendirme (geri bildirim) özelliği.
-- Değerlendirmelerin kendisi veritabanında TUTULMAZ: doğrudan yöneticinin e-postasına gönderilir.
-- Burada yalnızca (1) personel listesi (foto + ad soyad) ve (2) ayarlar saklanır.

create table staff_members (
  id uuid primary key default gen_random_uuid(),
  restaurant_id uuid not null references restaurants (id) on delete cascade,
  full_name text not null,
  photo_url text,
  sort_order integer not null default 0,
  created_at timestamptz not null default now(),
  constraint staff_members_name_length check (char_length(full_name) between 1 and 120),
  constraint staff_members_photo_url_length check (photo_url is null or char_length(photo_url) <= 2048)
);
create index staff_members_restaurant_sort_idx on staff_members (restaurant_id, sort_order);

-- "Bizi Değerlendirin" düğmesi: kapalıyken eskisi gibi Google bağlantısına gider,
-- açıkken müşteriye değerlendirme formu gösterilir ve sonuç feedback_email adresine gönderilir.
alter table settings add column feedback_by_email boolean not null default false;
alter table settings add column feedback_email text;
alter table settings add constraint settings_feedback_email_length
  check (feedback_email is null or char_length(feedback_email) <= 254);
