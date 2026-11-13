-- Hız sınırı ve giriş kilidi sayaçları artık veritabanında: sunucu yeniden başlayınca sıfırlanmaz, birden fazla sunucuda ortaktır.
-- Sabit pencere: window_start'tan itibaren pencere süresi boyunca hits artar, süre dolunca sayaç 1'den başlar.
create table rate_limits (
  key text primary key,
  hits integer not null,
  window_start timestamptz not null
);
create index rate_limits_window_idx on rate_limits (window_start);

-- Şifre sıfırlama: bağlantıdaki ham token saklanmaz, yalnızca SHA-256 özeti tutulur; tek kullanımlık ve kısa ömürlüdür.
create table password_reset_tokens (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references users (id) on delete cascade,
  token_hash text not null unique,
  expires_at timestamptz not null,
  created_at timestamptz not null default now()
);
create index password_reset_tokens_user_idx on password_reset_tokens (user_id);

-- Şifre değişince, bundan önce verilmiş oturum anahtarları (JWT) geçersiz sayılır.
alter table users add column password_changed_at timestamptz;
