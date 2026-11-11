-- Süper admin panelinde "son giriş" gösterimi için.
alter table users add column if not exists last_login_at timestamptz;
