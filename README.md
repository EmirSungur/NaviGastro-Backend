# NaviGastro

NaviGastro, kafe ve restoranlar için geliştirilmiş; hızlı, şık ve kolay yönetilen
profesyonel bir QR menü platformudur. Sipariş sistemine dönüşmeye çalışan karmaşık
bir restoran yazılımı değildir. Düşük kaliteli hazır QR menülerden daha şık, büyük
restoran otomasyonlarından ise daha sade ve kullanıcı dostudur.

Her restoran için şablon gibi görünmeyen, markaya özel bir dijital menü oluşturmanızı
sağlar. Kişiselleştirilebilir tema ve tasarım seçenekleri sayesinde restoranınızın
renklerini, görsel dilini ve marka kimliğini menünüze yansıtabilirsiniz. Böylece
müşterilerinize yalnızca ürün ve fiyatların sıralandığı basit bir sayfa değil, uygulama
benzeri hissettiren modern bir menü deneyimi sunarsınız.

NaviGastro'nun mobil uyumlu yönetim paneli, bilgisayarınızdan olduğu gibi telefonunuzdan
da rahatça kullanılabilir. Ürünleri ve kategorileri kolayca düzenleyebilir, görselleri
panel içinde kırpabilir, içerikleri sürükle-bırak ile sıralayabilir ve menünüzü
saniyeler içinde güncelleyebilirsiniz.

Türkçe, İngilizce, Almanca ve Rusça ürün, içerik ve alerjen bilgilerini tek panelden
yönetin. Turist müşterileriniz herhangi bir uygulama indirmeden menünüzü kendi dilinde
görüntüleyebilir. Çoklu işletme yapısı sayesinde tek bir restoranı veya birden fazla
şubeyi aynı sistem üzerinden yönetebilirsiniz.

Yazım hatalarına toleranslı akıllı arama, müşterilerin aradıkları ürüne daha kolay
ulaşmasını sağlar. Restoranınızın telefon, adres, konum, sosyal medya ve değerlendirme
bağlantıları menü içinde bir araya gelir. Böylece dijital menünüz yalnızca ürünlerinizi
gösteren bir araç değil, müşterilerinizle kurduğunuz tüm dijital temas noktalarını
birleştiren merkezi bir deneyime dönüşür.

NaviGastro ayrıca eski QR kodlarını geçersiz kılabilen QR değiştirme sistemi sunar.
Gerektiğinde yeni bir QR bağlantısı oluşturabilir, daha önce kullanılan bağlantıları
devre dışı bırakabilir ve menü erişimini kontrol altında tutabilirsiniz.

---

## Bu repo: backend

Spring Boot (Java 21) + PostgreSQL ile yazılmış REST API'dir. Arayüz ayrı repodadır:
[`NaviGastro-Frontend`](https://github.com/EmirSungur/NaviGastro-Frontend) (Next.js). İkisi **yan yana klonlanmış** olmalıdır;
ortak dağıtım dosyaları (Docker, sunucu rehberi) bu repoda, [`deploy/`](deploy/) klasöründedir.

| | |
|---|---|
| Dil / çatı | Java 21, Spring Boot 4.1, Spring Security (JWT), JPA |
| Veritabanı | PostgreSQL, şema Flyway migration'larıyla (`src/main/resources/db/migration`) |
| API sözleşmesi | OpenAPI: [`openapi/openapi.json`](openapi/openapi.json) (frontend tiplerini bundan üretir) |

## Hızlı başlangıç

Her şeyi (veritabanı + backend + frontend) Docker ile ayağa kaldırmak için:

```bash
cd deploy
docker compose up -d --build
```

Frontend http://localhost:3000, backend http://localhost:8080. Ayrıntı ve diğer ortamlar: [`deploy/README.md`](deploy/README.md).

Yalnızca backend'i yerelde çalıştırmak için (boş bir `navigastro` veritabanı ve `127.0.0.1:5432`'de Postgres gerekir):

```bash
./mvnw spring-boot:run
```

## Ortamlar (profiller)

| Profil | Ne zaman | Not |
|---|---|---|
| `dev` | Profil verilmezse varsayılan | Geliştirme varsayılanları (yerel veritabanı, geliştirme JWT sırrı) |
| `test` | `./mvnw test` | Ayrı, tek kullanımlık veritabanı (`deploy/docker-compose.test.yml`, port 5434) |
| `prod` | `SPRING_PROFILES_ACTIVE=prod` | **Hiçbir varsayılan yok**: `DB_*`, `JWT_SECRET`, `TOTP_ENCRYPTION_KEY`, `CORS_ALLOWED_ORIGINS`, `IMAGE_BASE_URL` eksikse başlamaz |

`prod`'da ayrıca migration'la gelen herkesin bildiği hesaplar (`testadmin`, `superadmin`) otomatik devre dışı bırakılır ve ilk
kurulumda `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD` ile gerçek bir süper admin oluşturulur.

## Testler

```bash
docker compose -f deploy/docker-compose.test.yml up -d --wait   # test veritabanı
./mvnw test
docker compose -f deploy/docker-compose.test.yml down -v
```

Testler gerçek Postgres'e karşı çalışır: yetki ve çok kiracılı erişim (`SecurityAccessTests`), süper admin uçları
(`SuperAdminPanelTests`) ve API sözleşmesi bekçisi (`OpenApiContractTest`). CI aynı testleri çalıştırır.

## API sözleşmesi ve hata kodları

- API değişirse `OpenApiContractTest` kırılır. Bilerek yaptıysanız `./mvnw test -Dopenapi.update=true` ile
  `openapi/openapi.json`'ı güncelleyin; frontend tarafında `npm run gen:api` ile tipler yeniden üretilir.
- `null` olabilen alanlar yanıt kayıtlarında `@Nullable` ile işaretlenir; aksi halde alan zorunlu sayılır.
- Hatalar **kod + parametre** olarak döner (`ErrorCode`, ör. `EMAIL_TAKEN`); kullanıcıya gösterilecek metni ve çevirisini
  frontend üretir. Yeni bir kod eklenirse frontend çevirisi yazılana kadar derlenmez.
- Ortak sınırlar (görsel boyutu, şifre uzunluğu) `application.yml`'de tek yerdedir ve `GET /api/config` ile istemciye verilir.
- Canlıda (`prod`) `/v3/api-docs` kapalıdır.

## Geliştirme hesapları

Migration'lar bazı hazır hesaplar ekler (şifreleri dosyalarda açıkça yazar, yalnızca geliştirme içindir):

- `testadmin` / `test1234`
- `superadmin` / `superadmin123`

## Canlıya kurulum

Kendi sunucuna kurulum rehberi: [`deploy/SUNUCU.md`](deploy/SUNUCU.md) (sunucu hazırlığı, HTTPS, güncelleme, yedekleme).
