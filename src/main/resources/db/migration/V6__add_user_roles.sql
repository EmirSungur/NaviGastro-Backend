-- Kullanıcı rolleri: platform seviyesinde yetki ayrımı.
--
--   RESTAURANT_ADMIN : Uygulamayı satın alan restoran/işletme sahibi. Yalnızca
--                      restaurant_admins tablosunda kendisine bağlanmış
--                      restoranların menüsünü yönetir. (Mevcut davranış.)
--   SUPER_ADMIN      : Platformun sahibi/geliştiricisi. Süper admin panelinden
--                      kullanıcıları oluşturur, düzenler ve siler.
--
-- Rol, restaurant_admins üyeliğinden bağımsızdır: bir SUPER_ADMIN aynı zamanda
-- bir restoranın yöneticisi de olabilir (üyelik satırı eklenirse).

alter table users add column role text not null default 'RESTAURANT_ADMIN';

alter table users add constraint users_role_valid
  check (role in ('RESTAURANT_ADMIN', 'SUPER_ADMIN'));

-- Panele ilk giriş için başlangıç süper admin hesabı.
-- DİKKAT: Şifre bu dosyada açıkça durduğu için herkes tarafından bilinir.
-- Canlıya çıkmadan önce panelden değiştirilmelidir.
--   E-posta       : superadmin@navigastro.dev
--   Kullanıcı adı : superadmin
--   Şifre         : superadmin123
insert into users (email, username, password_hash, role)
values (
  'superadmin@navigastro.dev',
  'superadmin',
  '$2a$10$mFGqLl08UycnlKi7GX305uKrGIIZsWS9HGCi9H8I.GWZyzsVCczPm',
  'SUPER_ADMIN'
);
