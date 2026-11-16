# NaviGastro: ortamlar ve dağıtım (deploy/)

Üç ortam var. Her birinin kendi veritabanı, ayarı ve compose dosyası var; birbirine karışmaz.

| Ortam | Ne için | Backend profili | Compose dosyası | Veritabanı |
|---|---|---|---|---|
| **dev** | Yerel geliştirme | `dev` (profil verilmezse varsayılan) | `docker-compose.yml` | `pgdata` volume'u, `127.0.0.1:5433` |
| **test** | Otomatik testler | `test` (testlerde otomatik) | `docker-compose.test.yml` | Tek kullanımlık, `127.0.0.1:5434`, her seferinde sıfırdan |
| **prod** | Canlı | `prod` | `docker-compose.prod.yml` | Dışarıya kapalı, yalnızca Docker ağında |

## dev

Bu klasörden çalıştırılır. Backend ve frontend repoları **yan yana** klonlanmış olmalı (`NaviGastro-Backend/` ve `NaviGastro-Frontend/`).

```bash
docker compose up -d --build
```

Frontend http://localhost:3000, backend http://localhost:8080. Geliştirme varsayılanları (şifre `123`, geliştirme JWT sırrı)
sadece bu ortamda geçerlidir. Migration'larla gelen hazır hesaplar: `testadmin / test1234`, `superadmin / superadmin123`.

## test

```bash
docker compose -f docker-compose.test.yml up -d --wait
cd .. && ./mvnw test
docker compose -f docker-compose.test.yml down -v
```

Testler dev veritabanına dokunmaz. CI'da `DB_URL` ortam değişkeniyle servis veritabanı verilir.

## prod

```bash
cp .env.prod.example .env.prod      # değerleri doldur, git'e ekleme
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --build
```

- **Varsayılan yok:** `DB_*`, `JWT_SECRET`, `TOTP_ENCRYPTION_KEY`, `CORS_ALLOWED_ORIGINS`, `IMAGE_BASE_URL`, `NEXT_PUBLIC_API_URL` eksikse
  ne compose ne de backend başlar. Geliştirme değerleriyle yanlışlıkla canlıya çıkılamaz.
- **Hazır hesaplar kapatılır:** Backend her açılışta `testadmin` ve `superadmin` hesaplarını (şifreleri hâlâ varsayılansa)
  devre dışı bırakır. İlk kurulumda `BOOTSTRAP_ADMIN_EMAIL` ve `BOOTSTRAP_ADMIN_PASSWORD` ile gerçek süper admin
  hesabı oluşturulur. Bu bilgiler yoksa ve aktif süper admin kalmayacaksa backend başlamaz (panelden kilitlenmeyi önler).
- **Ağ:** Backend ve frontend yalnızca `127.0.0.1`'e açılır, internete HTTPS'li bir ters vekil (nginx/Caddy) ile verin.
  Veritabanı hiç açılmaz.
- **Frontend adresi build'e gömülür:** `NEXT_PUBLIC_API_URL` değişirse `--build` ile yeniden kurun.

## Frontend ortamları

Frontend'de de aynı üç ortam var, ama ayar dosyalarıyla ayrılıyor:

| Ortam | Dosya | Not |
|---|---|---|
| dev | `NaviGastro-Frontend/.env.development` | `npm run dev` otomatik okur; backend `localhost:8080` |
| test | `NaviGastro-Frontend/.env.test` | Playwright okur; test backend'i `8081`, frontend `3001` |
| prod | dosya yok | `NEXT_PUBLIC_API_URL` build'e verilir (compose bunu `.env.prod`'dan alır) |

Prod build'i `NEXT_PUBLIC_API_URL` olmadan ya da `localhost` ile yapılırsa **hata verir**
(yerel production denemesi için `ALLOW_LOCAL_API=true`). Docker dev compose bunu kendisi verir.
Kişisel değişiklikler için `NaviGastro-Frontend/.env.local` (git'e girmez).

## Git

Backend ve frontend ayrı repolardır. Ortak dağıtım dosyaları (bu klasör) backend reposunda durur; frontend repo yan klasörde beklenir.

## Canlıya kurulum (kendi sunucu)

Sıfır bir Linux sunucudan canlıya çıkış rehberi: **[SUNUCU.md](SUNUCU.md)**. İçinde: sunucu hazırlığı, `deploy.sh` (güncelleme),
`backup.sh` (yedekleme), `Caddyfile.example` (HTTPS) ve GitHub'dan onaylı deploy (`.github/workflows/deploy-production.yml`).

## API sözleşmesi (backend ↔ frontend)

Backend'in API'si tek bir dosyada tanımlıdır: `NaviGastro-Backend/openapi/openapi.json` (OpenAPI 3.1). Frontend tiplerini
**bu dosyadan üretir**; elle yazılmış kopya yoktur.

- **Backend'de API'yi değiştirdiyseniz:** `OpenApiContractTest` kırılır (sözleşme dosyası güncel değil demektir).
  Bilerek yaptıysanız `./mvnw test -Dopenapi.update=true` ile dosyayı güncelleyin ve commit edin.
- **Frontend'de:** `cd ../NaviGastro-Frontend && npm run gen:api` sözleşmeyi kopyalayıp (`api/openapi.json`) tipleri yeniden üretir (`src/api/schema.d.ts`); ikisini de commit edin. Frontend CI'ı kopyayı backend'in güncel sözleşmesiyle karşılaştırır, unutulursa kırılır.
  Alan silindi/yeniden adlandırıldıysa `npm run typecheck` ilgili yerlerde hata verir. `npm run check:api` üretilmiş dosyanın
  güncel olduğunu doğrular.
- **Alan `null` olabiliyorsa** backend'de record bileşenine `@Nullable` (jspecify) ekleyin; aksi halde alan zorunlu ve null olamaz sayılır.
- **Yeni hata kodu** (`ErrorCode`) eklenirse frontend, çevirisi (`src/lib/api-error-text.ts` + `admin-i18n.tsx`) yazılana kadar derlenmez.
- **Ortak sınırlar** (görsel boyutu, şifre uzunluğu) `application.yml`'de tek yerdedir; frontend bunları `GET /api/config` ile okur.
- Canlıda (`prod` profili) `/v3/api-docs` kapalıdır.

## Yük testi ve performans

- **Yük testi:** `node deploy/load-test.mjs "<menü adresi>?t=<jeton>" 50 15` (ek paket gerekmez). Backend menü API'si ve frontend menü sayfası için kullanın; yalnızca kendi sisteminizi test edin. Mutlak rakamlar makineye ve o anki yüke göre değişir, karşılaştırmayı aynı oturumda yapın.
- **Menü önbelleği:** backend herkese açık menüyü restoran başına `navigastro.menu-cache-ttl-seconds` (varsayılan 10) saniye bellekte tutar; admin değişiklikleri en geç bu sürede yansır. QR jetonu her istekte ayrıca doğrulanır.
- **Yavaş sorgu logu:** Postgres, 500 ms'den uzun sorguları log'a yazar (`docker compose logs db`). Yönetilen veritabanında aynı ayar `log_min_duration_statement` ile sağlayıcı panelinden yapılır.
- **JVM / bağlantı havuzu:** heap, konteyner belleğinin %70'i (prod'da backend için `mem_limit: 2g`); sanal thread açık; Hikari havuzu `DB_POOL_SIZE` (varsayılan 15). Sunucu sayısı arttıkça toplam bağlantı (sunucu sayısı x havuz) Postgres'in `max_connections` sınırının altında kalmalı.
