-- Süper admin panelinden kullanıcıyı geçici devre dışı bırakma ve restoranı pasife alma.
alter table users add column if not exists is_active boolean not null default true;
alter table restaurants add column if not exists is_active boolean not null default true;
