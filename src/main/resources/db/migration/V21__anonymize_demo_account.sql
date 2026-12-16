-- V3 demo restoranın yöneticisini eskiden kişisel bir e-posta ve şifreyle oluşturuyordu.
-- V3 artık herkese açık demo hesabını oluşturuyor; daha önce kurulmuş veritabanlarını da ona çevirir.
-- Giriş: demo@navigastro.dev / demo1234 (prod'da ProdBootstrap bu hesabı kapatır; bkz. SeedAccounts)
update users
set email = 'demo@navigastro.dev',
    password_hash = '$2a$10$KUqqzErMyGGSPP27UI3z3erLZoid/EQf/WE6.Pgu/BLKflHOfybvq'
where id = '162d3568-9195-4fa6-b73a-494cd82a2fa3'
  and email <> 'demo@navigastro.dev';
