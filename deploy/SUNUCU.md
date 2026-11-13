# Kendi sunucuna kurulum (VPS)

Bu rehber sıfır bir Linux sunucudan (Ubuntu/Debian varsayıldı) canlıya çıkmayı anlatır. Sunucu alınmadan önce okunabilir.

## 0. Önce ne lazım

- Bir VPS (en az 2 GB RAM; backend + frontend + Postgres birlikte çalışır) ve ona yönelen **iki alan adı**:
  `menu.ornek.com` (frontend) ve `api.ornek.com` (backend). İkisinin DNS **A kaydı** sunucunun IP'sine bakmalı.
- Sunucuya SSH ile anahtarla girebilmek (şifreyle girişi kapatmak önerilir).

## 1. Sunucuyu hazırla (bir kez)

```bash
# Güvenlik duvarı: yalnızca SSH, HTTP ve HTTPS dışarıya açık
sudo ufw allow OpenSSH && sudo ufw allow 80 && sudo ufw allow 443 && sudo ufw enable

# Docker (resmi kurulum betiği) ve Caddy
curl -fsSL https://get.docker.com | sudo sh
sudo apt-get install -y caddy git curl

# Uygulamayı çalıştıracak kullanıcı (root değil)
sudo adduser --disabled-password --gecos "" deploy
sudo usermod -aG docker deploy
```

Veritabanı (5432) ve uygulama portları (8080, 3000) **dışarıya açılmaz**: compose onları yalnızca `127.0.0.1`'e bağlar,
dışarı yalnızca Caddy (80/443) çıkar.

## 2. Kodu ve ayarları koy

`deploy` kullanıcısıyla:

```bash
sudo mkdir -p /opt/navigastro && sudo chown deploy /opt/navigastro
cd /opt/navigastro
git clone https://github.com/EmirSungur/NaviGastro-Backend.git
git clone https://github.com/EmirSungur/NaviGastro-Frontend.git     # iki repo yan yana olmalı

cd NaviGastro-Backend/deploy
cp .env.prod.example .env.prod
chmod 600 .env.prod
nano .env.prod       # tüm değerleri doldur
chmod +x deploy.sh backup.sh
```

**`.env.prod` yalnızca sunucuda durur, GitHub'a hiçbir zaman girmez.** Gizli değerler (veritabanı şifresi, JWT sırrı) bu yüzden
GitHub secret'larında tutulmaz; GitHub'a yalnızca sunucuya bağlanma bilgisi verilir (bkz. 5).

Güçlü değer üretmek için: `openssl rand -base64 48` (JWT sırrı ve veritabanı şifresi için).

**E-postayla müşteri değerlendirmesi (isteğe bağlı):** Yönetici ayarlardan "Değerlendirmeleri e-postayla al"ı açarsa değerlendirmeler
yöneticinin e-postasına gönderilir (veritabanında saklanmaz). Bunun için `.env.prod` içine bir SMTP hesabı girilmelidir:
`MAIL_HOST`, `MAIL_PORT` (587 ya da 465), `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`. Gmail için "uygulama şifresi" kullanın
(`smtp.gmail.com`, 587). Bunlar boşsa özellik açıkken müşteri "gönderilemedi" uyarısı alır ve değerlendirme kaybolur; o yüzden
sunucuyu kurarken bu satırları doldurun ve bir deneme değerlendirmesi gönderin.

## 3. HTTPS

```bash
sudo cp Caddyfile.example /etc/caddy/Caddyfile
sudo nano /etc/caddy/Caddyfile        # alan adlarını kendinizinkilerle değiştirin
sudo systemctl reload caddy
```

Caddy sertifikaları kendisi alır ve yeniler. `.env.prod` içindeki üç adres (`CORS_ALLOWED_ORIGINS`, `IMAGE_BASE_URL`,
`NEXT_PUBLIC_API_URL`) bu alan adlarıyla **aynı** olmalı.

## 4. İlk çalıştırma

```bash
cd /opt/navigastro/NaviGastro-Backend/deploy
./deploy.sh
```

İlk açılışta backend, `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD` ile gerçek süper admin hesabını oluşturur ve
migration'la gelen herkesin bildiği hesapları (`testadmin`, `superadmin`) devre dışı bırakır. `https://menu.ornek.com/admin/login`
ile girin. Hesap oluştuktan sonra `.env.prod`'daki bu iki satırı boşaltabilirsiniz.

## 5. Güncelleme (her seferinde)

**Elle:** sunucuda `./deploy.sh` (iki repoyu çeker, yeniden derler, backend'in açıldığını doğrular).

**GitHub'dan onayla:** backend reposunda *Actions → Deploy (production) → Run workflow*. `production` ortamında
*Required reviewers* tanımlıysa önce sizden onay ister. Bunun için `production` ortamına şu **Secrets**'ları ekleyin:

| Secret | Değer |
|---|---|
| `SSH_HOST` | Sunucunun IP'si veya adı |
| `SSH_USER` | `deploy` |
| `SSH_PRIVATE_KEY` | Yalnızca bu iş için üretilmiş SSH özel anahtarı (parolasız) |
| `SSH_KNOWN_HOSTS` | `ssh-keyscan -H <sunucu>` çıktısı (sunucu kimliğini sabitler) |

Anahtar üretme: `ssh-keygen -t ed25519 -f deploy_key -N ""`; **açık** anahtarı (`.pub`) sunucuda
`/home/deploy/.ssh/authorized_keys`'e ekleyin, **özel** anahtarı secret'a yapıştırın, sonra yerel kopyayı silin.
İsteğe bağlı *Variable*: `DEPLOY_PATH` (varsayılan `/opt/navigastro/NaviGastro-Backend/deploy`).

## 6. Yedekleme (mutlaka kurun)

```bash
sudo mkdir -p /var/backups/navigastro && sudo chown deploy /var/backups/navigastro
cd /opt/navigastro/NaviGastro-Backend/deploy
# Bildirim almak için ntfy.sh/<gizli-bir-ad> gibi bir adres verin (telefona ntfy uygulamasını kurup aynı adı dinleyin); vermezseniz atlayın
ALERT_WEBHOOK_URL=https://ntfy.sh/navigastro-gizli-bir-ad ./install-cron.sh
```

Tek komut üç iş kurar (tekrar çalıştırmak güvenlidir; `./install-cron.sh --show` yazacaklarını gösterir, `--remove` kaldırır):

- **Her gece 03:30 yedek** (`backup.sh`): veritabanı + görseller, alınan yedeğin bütünlüğü de kontrol edilir. **Yedekler en fazla 14 gün tutulur**
  (`KEEP_DAYS`, daha eskisi silinir); disk sonsuza kadar dolmaz.
- **Her pazar geri yükleme denemesi** (`verify-backup.sh`): en yeni yedeği geçici bir veritabanına yükleyip satır sayılarını canlıyla
  karşılaştırır. **Geri yüklenemeyen bir yedeği** felaket günü değil bu kontrolde fark edersiniz. Çıktıda `TAMAM` görmelisiniz; `HATA` bozuktur.
- **Her 5 dakikada nöbetçi** (`watchdog.sh`): site ya da backend yanıt vermiyorsa, disk %85'i aşarsa ya da son yedek 30 saatten eskiyse
  bildirim gönderir. Aynı sorun için saatte bir hatırlatır, düzelince "Düzeldi" der. Kayıt: `/var/log/navigastro-cron.log`.

Yedekler aynı sunucuda durduğu için sunucu giderse onlar da gider: klasörü **başka bir yere** (başka bir makine, nesne depolama)
düzenli kopyalayın.

**Geri yükleme** (felaket durumunda; mevcut veriyi ezer):

```bash
cd /opt/navigastro/NaviGastro-Backend/deploy
./restore.sh /var/backups/navigastro/db-YYYY-MM-DD-HHMM.sql.gz /var/backups/navigastro/uploads-YYYY-MM-DD-HHMM.tar.gz
```

Betik onay ister ("evet" yazın), backend/frontend'i durdurur, veritabanını ve görselleri yedekle değiştirir, servisleri yeniden
başlatır. Yalnızca veritabanını yüklemek için görsel dosyasını vermeyin. Canlıya dokunmadan denemek için: `--db deneme_adi`.

## 7. Sorun giderme

| Belirti | Bakılacak |
|---|---|
| Backend açılmıyor | `docker compose -f docker-compose.prod.yml --env-file .env.prod logs backend` — eksik değişken hatası görürsünüz |
| Site açılıyor ama giriş/menü hata veriyor | `NEXT_PUBLIC_API_URL` yanlışsa frontend'i **yeniden derleyin** (`./deploy.sh`); bu adres build'e gömülür |
| Görseller görünmüyor | `IMAGE_BASE_URL` ve Caddy'nin `api.` alan adı uyuşuyor mu |
| Sertifika alınamıyor | DNS A kayıtları sunucuya bakıyor mu, 80/443 açık mı |
| Önceki sürüme dönmek | `.deploy/history.log`'daki commit'lere iki repoda `git checkout <commit>` yapıp `./deploy.sh` |
