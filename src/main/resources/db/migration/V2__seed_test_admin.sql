-- Ekip içi geliştirme/test amaçlı sabit bir admin hesabı ve restoran.
-- Diğer tüm migration'lar gibi bu da her ortamda (prod dahil) uygulanır —
-- bilerek böyle: bu hesap kalıcı bir ekip/destek hesabı olarak tasarlandı.
--
-- Giriş bilgileri:
--   E-posta:        test@navigastro.dev
--   Kullanıcı adı:  testadmin   (e-posta yerine bununla da giriş yapılabilir)
--   Şifre:          test1234
--   Restoran slug'ı: test-restoran

insert into users (email, username, password_hash)
values ('test@navigastro.dev', 'testadmin', '$2a$10$Nou8OR1xQLiEQjRsosaPpOLaIxNQ6Z5dLd.ewQIoXSI.uV5YXr9R2');

insert into restaurants (slug, name)
values ('test-restoran', 'Test Restoran');

insert into restaurant_admins (user_id, restaurant_id)
select u.id, r.id
from users u, restaurants r
where u.email = 'test@navigastro.dev' and r.slug = 'test-restoran';
