# Masera POS: Kapsamlı Ürün ve Teknik Durum Raporu

**Tarih:** 18 Aralık 2026
**İncelenen sürüm:** `97d36ad` commit'i ve üzerindeki commit edilmemiş değişiklikler
**Kaynak:** `backend/src`, Flyway migration'ları, `docs/` ve gerçek test çıktısı

## Kısa özet

- Masera POS bugün bir **POS değil, POS'un güvenli temelidir.** İşletme kaydı, giriş, personel, rol, izin ve işlem kaydı (audit) çalışır. Masa, adisyon, sipariş, ödeme ve stok **henüz yoktur**.
- Yalnızca backend (sunucu tarafı) vardır. Depoda kullanıcı arayüzü yoktur.
- Son test sonucu: **456 test, 0 hata, 0 atlanan**.
- Company, User, Role, Permission, Authentication ve Audit modülleri kapsamlarındaki işler için **tamamlandı** ve dondurulabilir (Bölüm 15). Bilinen eksikleri Bölüm 14.2'dedir.
- **Gerçek müşteriye açılmaya hazır değildir.** Ürün işlevleri eksiktir ve bir yüksek risk açıktır: işletme sahibi parolasını **unutursa** API'den kurtaramaz.
- Geliştirme veritabanı hâlâ V5'tedir. V6–V9 bekliyor ve uygulama ilk açıldığında **kendiliğinden** uygulanır; önce yedek alın (Bölüm 8).

### Terimler

| Terim | Anlamı |
|---|---|
| Tenant (kiracı) | Sistemi kullanan, verisi diğerlerinden ayrılmış işletme. Burada tenant = şirket. |
| JWT | Girişten sonra verilen, sunucunun imzaladığı süreli dijital kimlik kartı |
| Authentication | Kimlik doğrulama: "Sen kimsin?" |
| Authorization | Yetkilendirme: "Bunu yapabilir misin?" |
| Migration | Veritabanı yapısını sırayla değiştiren, numaralı SQL dosyası |
| Transaction | Ya tamamı uygulanan ya da tamamı geri alınan işlem grubu |

---

## Bölüm 1 – Ürünün genel tanımı

**Masera POS nedir?** Türkiye'deki kafe ve restoranlar için abonelikle sunulması planlanan bir işletme yönetim yazılımıdır (`docs/PRODUCT_REQUIREMENTS.md`, taslak 0.1).

**Hangi problemi çözmeyi amaçlıyor?** Masa, adisyon, sipariş, mutfak, ödeme, stok ve personel işlerini tek yerde toplamak; elle yapılan işlerden doğan hataları ve kesintilerde veri kaybını azaltmak.

**Hedef kitle:** Önce küçük ve orta ölçekli kafeler, ardından restoranlar.

**SaaS modeli:** Bütün işletmeler aynı uygulamayı ve veritabanını kullanır, verileri `company_id` ile ayrılır. Abonelik, ücretlendirme ve 15 günlük deneme yalnızca dokümanda vardır; **kodda abonelik yoktur**.

**Şirket ve tenant:** Her işletme `companies` tablosunda bir kayıttır. Kullanıcılar, roller, izin atamaları ve audit kayıtları bir şirkete bağlıdır (Bölüm 6).

| Alan | Dokümanda | Kodda |
|---|---|---|
| İşletme kaydı ve yönetimi | Var | **Çalışıyor** |
| Personel hesabı yönetimi | Var | **Çalışıyor** (ad, soyad ve geçici şifre kuralı hariç) |
| Rol ve izin yönetimi | Var | **Çalışıyor** |
| Kritik işlemlerin kaydı | Var | **Çalışıyor** (kullanıcı, rol, izin ve şirket işlemleri için) |
| Masa, adisyon, sipariş, mutfak, ödeme, ürün, stok, müşteri, rapor | Var | Yok |
| Arayüz (telefon, tablet, bilgisayar) | Var | Yok |

---

## Bölüm 2 – Uygulamanın şu anda yapabildikleri

Aksi yazılmadıkça her özellik geçerli JWT, aktif kullanıcı, aktif şirket ve belirtilen izni gerektirir.

### 2.1 Company Management (şirket yönetimi)

#### Şirket kaydı

- **Ne işe yarar?** Yeni işletmeyi ve sahibini oluşturur.
- **Kim kullanabilir?** Herkes; giriş gerekmez.
- **Nereden çalışır?** `POST /api/companies` → `CompanyServiceImpl.createCompany`
- **Nasıl gerçekleşir?** E-posta ve telefon çakışması kontrol edilir. Sonra şirket, `OWNER` rolü, rolün tüm izinleri ve `owner` kullanıcısı tek transaction'da oluşur. Bir adım başarısız olursa hiçbiri kalmaz.
- **Güvenlik:** Alan doğrulaması ve benzersizlik. Parola BCrypt ile saklanır. Hız sınırı ve e-posta doğrulaması **yoktur**.
- **Veriler:** `companies`, `roles`, `role_permissions`, `users`, `audit_logs`
- **Ne döner?** 201 ve şirket bilgisi. Personelin girişte kullanacağı `portalAddress` de buradadır.

#### Şirket bilgisini görüntüleme ve güncelleme

- **Ne işe yarar?** Kendi işletmesinin adını, e-postasını ve telefonunu gösterir veya değiştirir.
- **Kim kullanabilir?** `COMPANY_READ` / `COMPANY_UPDATE`
- **Nereden çalışır?** `GET /api/companies/me`, `PUT /api/companies`
- **Nasıl gerçekleşir?** Şirket istekten değil JWT'den bulunur.
- **Güvenlik:** Başka şirket seçilemez; e-posta ve telefon başka şirkette varsa 409. **E-postayı yalnızca sahip değiştirebilir**; başkası denerse bütün istek 403 alır ve hiçbir alan değişmez.
- **Veriler:** `companies`; audit'e yalnızca değişen alan adları yazılır.
- **Ne döner?** 200 ve şirket bilgisi.
- **Dikkat:** E-posta aynı zamanda sahibin giriş adresidir. Değişince yeni adres hemen geçerli olur; adresin gerçekten sahibe ait olduğu doğrulanmaz.

#### Şirketi pasifleştirme ve aktifleştirme

- **Ne işe yarar?** İşletmeyi veri silmeden kapatır veya geri açar.
- **Kim kullanabilir?** `COMPANY_DEACTIVATE` / `COMPANY_ACTIVATE`
- **Nereden çalışır?** `DELETE /api/companies`, `PATCH /api/companies/activate`
- **Nasıl gerçekleşir?** `is_active` alanı değişir; kullanıcılar ve roller aynen kalır.
- **Güvenlik:** Pasif şirketin bütün token'ları sonraki istekte 401 alır. Yalnızca aktifleştirme isteği kabul edilir.
- **Veriler:** `companies.is_active`, audit kaydı
- **Ne döner?** 204 / 200
- **Sınırlama:** Pasif şirkete giriş yapılamadığı için, eldeki token'ın süresi dolunca API'den geri açılamaz.

### 2.2 User Management (personel yönetimi)

#### Kullanıcı oluşturma

- **Ne işe yarar?** İşletmeye personel hesabı açar.
- **Kim kullanabilir?** `USER_CREATE`
- **Nereden çalışır?** `POST /api/users` → `UserServiceImpl.createUser`
- **Nasıl gerçekleşir?** Şirket ve oluşturan kişi JWT'den alınır; kullanıcı adı ve rol kontrol edilir.
- **Güvenlik:** `OWNER` rolü atanamaz (400). Rol aynı şirketten olmalıdır. İşlemi yapan, rolün bütün izinlerine kendisi de sahip olmalıdır (403).
- **Veriler:** `users`, `audit_logs`
- **Ne döner?** 201 ve parolasız kullanıcı bilgisi.

#### Kullanıcıları görüntüleme

- **Ne işe yarar?** Tek kullanıcıyı veya sayfalı listeyi gösterir.
- **Kim kullanabilir?** `USER_READ`
- **Nereden çalışır?** `GET /api/users/{uuid}`, `GET /api/users`
- **Nasıl gerçekleşir?** `isActive` ile süzülebilir ve sıralanabilir.
- **Güvenlik:** Yalnızca kendi şirketi. Parola alanına göre sıralama reddedilir.
- **Veriler:** Değişiklik yapmaz.
- **Ne döner?** 200; başka şirketin kullanıcısı için 404.

#### Kullanıcı güncelleme

- **Ne işe yarar?** Kullanıcı adı ve rolü, isteğe bağlı olarak başka bir personelin parolasını değiştirir.
- **Kim kullanabilir?** `USER_UPDATE`
- **Nereden çalışır?** `PUT /api/users/{uuid}`
- **Nasıl gerçekleşir?** Parola gönderilmezse aynı kalır.
- **Güvenlik:** Sahibin hesabı değiştirilemez (409). Kişi kendi parolasını buradan değiştiremez (409). Hedefin etkin izinlerinin hepsi işlemi yapanda yoksa 403; hedefin işlem öncesindeki izinleri esas alınır. Daha güçlü rol atanamaz (403). Parola değişince hedefin eski token'ları geçersiz kalır.
- **Veriler:** `users`, audit kaydı
- **Ne döner?** 200 ve güncel bilgi.

#### Kullanıcı pasifleştirme ve aktifleştirme

- **Ne işe yarar?** Personelin erişimini kapatır veya geri açar; kayıt silinmez.
- **Kim kullanabilir?** `USER_DEACTIVATE` / `USER_ACTIVATE`
- **Nereden çalışır?** `DELETE /api/users/{uuid}`, `PATCH /api/users/{uuid}/activate`
- **Nasıl gerçekleşir?** `is_active` değişir; eski token sonraki istekte geçersizdir.
- **Güvenlik:** Sahip pasifleştirilemez, kimse kendini pasifleştiremez (409). Daha yetkili personel pasifleştirilemez ve aktifleştirilemez (403).
- **Veriler:** `users.is_active`, audit kaydı
- **Ne döner?** 204 / 200

### 2.3 Role Management (rol yönetimi)

- **Ne işe yarar?** Garson veya kasiyer gibi görev tanımları oluşturur, listeler, yeniden adlandırır ve siler.
- **Kim kullanabilir?** `ROLE_CREATE`, `ROLE_READ`, `ROLE_UPDATE`, `ROLE_DELETE`
- **Nereden çalışır?** `/api/roles` → `RoleServiceImpl`
- **Nasıl gerçekleşir?** Rol adını şirket seçer. Yeni rol **izinsiz** başlar.
- **Güvenlik:** Aynı ad (harf farkı dahil) 409. Kullanıcısı olan rol silinemez (409). `OWNER` rolü oluşturulamaz, değiştirilemez ve silinemez (409).
- **Veriler:** `roles`. Silmede rolün izin kayıtları da silinir. Audit kaydı yazılır.
- **Ne döner?** 201, 200 veya 204

### 2.4 Permission Management (izin yönetimi)

- **Ne işe yarar?** Rollere izin, tek tek kullanıcılara ek izin (GRANT) veya yasak (DENY) verir.
- **Kim kullanabilir?** Katalog `PERMISSION_READ`; rol izinleri `ROLE_READ` / `ROLE_PERMISSION_MANAGE`; kullanıcı izinleri `USER_READ` / `USER_PERMISSION_MANAGE`
- **Nereden çalışır?** `PermissionController` → `PermissionService`
- **Nasıl gerçekleşir?** `PUT`, listenin tamamını değiştirir; gönderilmeyen izin kaldırılır.
- **Güvenlik:** Kimse kendisinde olmayan izni veremez, böyle bir yasağı kaldıramaz (403) ve kendi izin yönetimi yetkisini düşüremez (409). Daha yetkili bir personelin yetkisi, kişisel izinlerinden veya rolünden azaltılamaz (403). Sahibin izinleri değiştirilemez (409). Bilinmeyen kod 400.
- **Veriler:** `role_permissions`, `user_permissions`, audit kaydı
- **Ne döner?** 200 ve güncel izinler. Kullanıcı cevabında hesaplanmış `effective` liste de vardır.

### 2.5 Authentication (giriş)

- **Ne işe yarar?** Kullanıcıya süreli erişim token'ı verir.
- **Kim kullanabilir?** Herkese açık; aktif şirketin aktif kullanıcısı başarılı olur.
- **Nereden çalışır?** `POST /api/auth/login` → `AuthenticationService.login`
- **Nasıl gerçekleşir?** Bölüm 4.
- **Güvenlik:** Deneme sınırı, BCrypt ve her hatada aynı mesaj.
- **Veriler:** Veritabanına yazmaz; deneme sayaçları bellektedir.
- **Ne döner?** 200 ile `accessToken`, `tokenType`, `expiresIn`; hatada 400, 401 veya 429.

#### Kendi parolasını değiştirme

- **Ne işe yarar?** Kullanıcı, mevcut parolasını girerek yenisini belirler.
- **Kim kullanabilir?** Sahip dahil her aktif kullanıcı; izin gerekmez.
- **Nereden çalışır?** `PUT /api/auth/password` → `PasswordChangeService.changeOwnPassword`
- **Nasıl gerçekleşir?** Hesap JWT'den okunur, mevcut parola doğrulanır, yeni parola yazılır.
- **Güvenlik:** Yanlış mevcut parola 400. Denemeler girişle aynı sınıra tabidir (429).
- **Veriler:** `users.password`, `users.token_version`, audit kaydı; hepsi aynı transaction'da.
- **Ne döner?** 204. Kullanıcının bütün token'ları geçersiz kalır ve yeniden giriş gerekir.

### 2.6 JWT

- **Ne işe yarar?** Giriş yapan kişiyi sonraki isteklerde tanıtır.
- **Kim kullanabilir?** Giriş yapan her kullanıcı.
- **Nereden çalışır?** `JwtService` üretir, `JwtConfig` içindeki `JwtDecoder` doğrular.
- **Nasıl gerçekleşir?** `Authorization: Bearer <token>` başlığıyla gönderilir.
- **Güvenlik:** HS256 imza, süre kontrolü, açılışta anahtar doğrulaması, parola değişince geçersizleşme.
- **Veriler:** Sunucuda saklanmaz.
- **Ne döner?** Token geçersizse 401.

### 2.7 Audit Log (işlem kaydı)

- **Ne işe yarar?** Kimin hangi kritik değişikliği ne zaman yaptığını gösterir.
- **Kim kullanabilir?** `AUDIT_READ`
- **Nereden çalışır?** `GET /api/audit-logs` → `AuditLogService.getAuditLogs`
- **Nasıl gerçekleşir?** Kayıtları servisler kendiliğinden yazar; API'den kayıt eklenemez.
- **Güvenlik:** Yalnızca kendi şirketi. Değiştirme ve silme veritabanında engellidir.
- **Veriler:** `audit_logs`
- **Ne döner?** 200 ve en yeniden eskiye sayfalı liste.

### 2.8 Validation (veri doğrulama)

- **Ne işe yarar?** Eksik veya hatalı isteği iş mantığına ulaşmadan durdurur.
- **Kim kullanabilir?** Bütün isteklerde otomatik.
- **Nereden çalışır?** DTO'lardaki anotasyonlar ve `validation` paketi.
- **Nasıl gerçekleşir?** Spring, `@Valid` işaretli gövdeyi denetler.
- **Güvenlik:** Parola bayt sınırı ve sıralama izin listesi dahil.
- **Veriler:** Hatalı istekte veri değişmez.
- **Ne döner?** 400 ve alan bazında hata listesi.

### 2.9 Exception Handling (hata yönetimi)

- **Ne işe yarar?** Bütün hataları aynı biçimde döndürür.
- **Kim kullanabilir?** Bütün isteklerde otomatik.
- **Nereden çalışır?** `GlobalExceptionHandler` ve filtreler için `SecurityErrorHandler`.
- **Nasıl gerçekleşir?** Her hata sınıfı bir HTTP koduna eşlenir.
- **Güvenlik:** SQL ve iç ayrıntılar istemciye gitmez.
- **Veriler:** Değişiklik yapmaz.
- **Ne döner?** `CustomErrorResponse` (Bölüm 10).

### 2.10 Logging ve Request ID

- **Ne işe yarar?** Bir müşterinin yaşadığı hatayı loglarda bulmayı sağlar.
- **Kim kullanabilir?** Bütün isteklerde otomatik.
- **Nereden çalışır?** `CorrelationIdFilter`
- **Nasıl gerçekleşir?** Güvenli biçimdeyse gelen `X-Request-Id` kullanılır, yoksa yenisi üretilir; log satırlarına eklenir.
- **Güvenlik:** Yalnızca harf, rakam ve tire kabul edilir; loglara sahte satır eklenemez.
- **Veriler:** Veritabanına yazmaz.
- **Ne döner?** Cevapta `X-Request-Id` başlığı.

---

## Bölüm 3 – Kullanıcı rolleri ve yetki modeli

**OWNER** işletmenin tek sahibidir. Yalnızca şirket kaydında oluşur, kullanıcı adı `owner`'dır ve 17 iznin tamamına sahiptir. Hesabı, rolü ve izinleri kullanıcı ve rol işlemleriyle değiştirilemez; bu kural sahibin kendisi için de geçerlidir. Sahip yalnızca kendi parolasını (`PUT /api/auth/password`) ve şirket e-postasını değiştirebilir.

**Normal personel**, şirketin tanımladığı bir role bağlı kullanıcıdır. Yapabilecekleri rolünden ve kişisel izinlerinden gelir. Her kullanıcının tam olarak bir rolü vardır.

Garson, kasiyer ve yönetici gibi roller **hazır gelmez**; işletme kendisi oluşturur.

### İzin türleri

- **Role permission:** Roldeki herkese verilir (`role_permissions`).
- **User permission:** Yalnızca bir kişiye özeldir (`user_permissions`). `GRANT` ek izin, `DENY` yasaktır.

### Hesaplama

`Etkin izinler = (Rol izinleri ∪ Kullanıcı GRANT) − Kullanıcı DENY`

| Örnek | Rol | GRANT | DENY | Sonuç |
|---|---|---|---|---|
| Ali, garson | `USER_READ` | – | – | `USER_READ` |
| Ayşe, kıdemli garson | `USER_READ` | `USER_CREATE` | – | `USER_READ`, `USER_CREATE` |
| Can, kısıtlı müdür | `USER_READ`, `ROLE_DELETE` | – | `ROLE_DELETE` | `USER_READ` |

**DENY neden önceliklidir?** "Bu kişi bunu kesinlikle yapmasın" kararı, rolü sonradan genişletilse de geçerli kalsın diye. Aynı izin bir kişiye hem GRANT hem DENY verilemez; birincil anahtar buna izin vermez.

### Başka bir personeli yönetme sınırı

Bir personeli güncellemek, rolünü değiştirmek, yetkisini azaltmak, pasifleştirmek veya aktifleştirmek için onun **bütün etkin izinlerine** sahip olmak gerekir (`PermissionService.requireActorCanManageUser`). Rol hiyerarşisi yoktur; yalnızca yukarıdaki formülle hesaplanan izinler karşılaştırılır.

| İşlemi yapan | Hedef | Sonuç |
|---|---|---|
| Şef: `USER_READ`, `USER_UPDATE` | Garson: `USER_READ` | İzin verilir |
| Şef: `USER_READ`, `USER_UPDATE` | Müdür: `USER_READ`, `USER_UPDATE`, `AUDIT_READ` | 403 |
| Aynı şef | Aynı müdür, `AUDIT_READ` için DENY var | İzin verilir |

**Yetki azaltma** iki yoldan yapılabilir ve ikisi de değişiklik yazılmadan önce denetlenir:

- **Kişisel izinler:** Yeni DENY eklemek veya GRANT kaldırmak, hedefin bütün etkin izinlerine sahip olmayı gerektirir.
- **Rol izinleri:** Rolden izin kaldırılınca etkin izni azalacak her kullanıcı (pasifler dahil) denetlenir. Biri bile daha yetkiliyse istek, içindeki eklemelerle birlikte reddedilir. Kaldırılan izin için kişisel GRANT veya DENY kaydı olan kullanıcının yetkisi değişmez, bu yüzden denetime girmez.

### Karar nasıl verilir?

1. Controller'daki `@PreAuthorize("@authz.has('KOD')")`, `AuthorizationService.has` metodunu çağırır.
2. `PermissionRepository.decide` tek sorguyla kullanıcının ve şirketin aktifliğini, güncel token sürümünü ve izni okur.
3. Kullanıcı bulunamazsa, kullanıcı ya da şirket pasifse veya token parola değişikliğinden önce verilmişse **401**, izin yoksa **403** döner.
4. Önbellek yoktur: değişiklik bir sonraki istekte geçerlidir. Sorgu hata verirse erişim verilmez.

### İzin kodları

| Modül | Kod | Koruduğu işlem |
|---|---|---|
| COMPANY | `COMPANY_READ` | Şirket bilgisini görme |
| COMPANY | `COMPANY_UPDATE` | Ad ve telefonu değiştirme (e-posta yalnızca sahibe açıktır) |
| COMPANY | `COMPANY_DEACTIVATE` | Şirketi pasifleştirme |
| COMPANY | `COMPANY_ACTIVATE` | Şirketi aktifleştirme |
| USER | `USER_READ` | Kullanıcıları ve izinlerini görme |
| USER | `USER_CREATE` | Kullanıcı oluşturma |
| USER | `USER_UPDATE` | Daha yetkili olmayan personelin adını, rolünü ve parolasını değiştirme |
| USER | `USER_DEACTIVATE` | Daha yetkili olmayan personeli pasifleştirme |
| USER | `USER_ACTIVATE` | Daha yetkili olmayan personeli aktifleştirme |
| USER | `USER_PERMISSION_MANAGE` | Kullanıcıya özel izin ve yasak yönetimi |
| ROLE | `ROLE_READ` | Rolleri ve izinlerini görme |
| ROLE | `ROLE_CREATE` | Rol oluşturma |
| ROLE | `ROLE_UPDATE` | Rol adını değiştirme |
| ROLE | `ROLE_DELETE` | Rol silme |
| ROLE | `ROLE_PERMISSION_MANAGE` | Rolün izinlerini değiştirme |
| PERMISSION | `PERMISSION_READ` | İzin kataloğunu görme |
| AUDIT | `AUDIT_READ` | İşlem kayıtlarını görme |

---

## Bölüm 4 – Authentication ve login akışı

### LoginRequest alanları

| Alan | Sahip girişi | Personel girişi |
|---|---|---|
| `portalAddress` | Gönderilmez | İşletmenin giriş kodu (UUID) |
| `identifier` | Şirket e-postası | Kullanıcı adı |
| `password` | Parola | Parola |

Sahip isterse `portalAddress` ve `owner` kullanıcı adıyla da girebilir.

### Adım adım

```mermaid
flowchart TD
    A[POST /api/auth/login] --> B{Alanlar dolu mu?}
    B -- Hayır --> E400[400]
    B -- Evet --> C{IP sınırı aşıldı mı?}
    C -- Evet --> E429[429 + Retry-After]
    C -- Hayır --> D[Şirketi bul: portalAddress veya e-posta]
    D --> F[Aktif şirketin aktif kullanıcısını ara]
    F --> G{Hesap sınırı aşıldı mı?}
    G -- Evet --> E429
    G -- Hayır --> H[BCrypt ile parolayı karşılaştır]
    H --> I{Kullanıcı var ve parola doğru mu?}
    I -- Hayır --> E401[401, tek tip mesaj]
    I -- Evet --> J[Bu IP ve hesabın sayacını sil]
    J --> K[JWT üret, 200 dön]
```

- **Kullanıcı bulma:** E-posta kırpılıp küçük harfe çevrilir. Kullanıcı adında harf büyüklüğü fark etmez; Türkçe `I/İ/i` ayrımı da sorun çıkarmaz.
- **BCrypt:** Parola geri çevrilemeyen bir özet olarak saklanır. Kullanıcı bulunamasa da sahte bir özetle karşılaştırma yapılır ki cevap süresi hesabın varlığını ele vermesin. Gerçek süre farkı ölçülmemiştir.
- **Pasif kullanıcı veya pasif şirket:** Giriş yapamaz, aynı 401'i alır.
- **Token süresi:** `JWT_EXPIRATION` (milisaniye) ile ayarlanır; verilmezse 900 saniyedir. Cevaptaki `expiresIn` saniyedir. Süre dolunca yeniden giriş gerekir.
- **Süre ayarının durumu:** Kod varsayılanı, test ayarı, belgeler ve artık `.env.example` 900 saniyedir. Yerel `backend/.env` ise değeri **3600 saniye** olarak verir ve varsayılanı ezer; bu bilgisayarda geçerli süre budur. `.env` değiştirilmedi. `.env.example` içindeki 3600 değeri, JWT eklenirken yazılmış ve commit edilmemişti; neden farklı seçildiği **bilinmiyor**.

### Giriş denemesi sınırı

`LoginRateLimiter`, başarısız denemeleri bellekte sabit zaman penceresiyle sayar:

| Sayaç | Varsayılan | Amaç |
|---|---|---|
| Aynı IP ve aynı hesap | 5 / 5 dakika | Parola tahminini yavaşlatmak |
| Aynı IP, bütün hesaplar | 30 / 5 dakika | Hesap adı değiştirerek denemeyi durdurmak |
| Aynı hesap, bütün IP'ler | 30 / 15 dakika | Çok IP'li saldırıyı sınırlamak |

- Engelliyken yapılan denemeler süreyi uzatmaz; kalıcı kilit yoktur.
- Deneme parola kontrolünden önce sayılır, bu yüzden aynı anda gönderilen istekler sınırı aşamaz.
- `X-Forwarded-For` varsayılan olarak okunmaz. Proxy arkasında yalnızca `TRUSTED_PROXIES` adreslerinden gelirse dikkate alınır.
- Sayaçlar uygulama yeniden başlayınca sıfırlanır ve sunucular arasında paylaşılmaz.

### 401, 403 ve 429 farkı

| Kod | Anlamı | İstemci ne yapmalı? |
|---|---|---|
| 401 | Kim olduğun doğrulanamadı | Yeniden giriş |
| 403 | Kim olduğun belli, bu işe iznin yok | Yöneticiden izin istemek |
| 429 | Çok fazla başarısız giriş | `Retry-After` saniye beklemek |

---

## Bölüm 5 – JWT ve Spring Security mimarisi

### Bir isteğin yolu

1. **`CorrelationIdFilter`** isteğe kimlik verir.
2. **`SecurityFilterChain`** (`SecurityConfig`) adresin herkese açık olup olmadığına bakar.
3. **OAuth2 Resource Server** filtresi `Bearer` token'ı alır; **`JwtDecoder`** imzayı ve süreyi doğrular. Geçersizse `SecurityErrorHandler` 401 döner.
4. Kimlik **`SecurityContextHolder`** içine konur; istek boyunca buradan okunur.
5. Spring adresi controller metoduyla eşler, gövdeyi okur ve doğrular.
6. **Method Security** (`@EnableMethodSecurity`), metottan hemen önce `@PreAuthorize` ifadesini çalıştırır. `@authz.has(...)` veritabanından karar verir.
7. Controller ve service çalışır. Service, şirketi ve kullanıcıyı **`CurrentUserService`** üzerinden JWT'den alır.

5. adım 6. adımdan önce olduğu için yetkisiz kullanıcı, hatalı bir gövde gönderirse 403 yerine 400 alabilir. Bu bir veri sızıntısı değildir.

### Bileşenler

| Bileşen | Görevi |
|---|---|
| `JwtEncoder` | Girişte token'ı imzalar |
| `JwtDecoder` | Gelen token'ı doğrular; yalnızca HS256 kabul eder |
| `JwtConfig` | `JWT_SECRET`'ı açılışta doğrular: geçerli Base64 ve en az 32 bayt. Değilse uygulama açılmaz. |
| `CurrentUserService` | `sub` ve `companyId` değerlerini okur; eksik veya bozuksa 401 |
| `SecurityErrorHandler` | Filtrelerdeki 401/403 cevabını standart biçime çevirir |

HS256'da imzalama ve doğrulama aynı gizli anahtarla yapılır. Anahtar sızarsa saldırgan geçerli token üretebilir. Anahtar değiştirilirse bütün oturumlar düşer; kademeli anahtar değişimi yoktur.

### JWT içeriği

| Claim | Değer |
|---|---|
| `sub` | Kullanıcı UUID |
| `companyId` | Şirket UUID |
| `role` | Giriş anındaki rol adı; **yetki kararında kullanılmaz** |
| `tokenVersion` | Giriş anındaki `users.token_version`; güncel değerle eşleşmezse 401 |
| `iat`, `exp` | Üretim ve bitiş zamanı |

### Public ve korunan endpoint'ler

- **Public:** `POST /api/auth/login`, `POST /api/companies`, `GET /actuator/health` ve alt adresleri.
- **Korunan:** Diğer her şey. `PermissionIntegrationTest`, izni unutulan bir controller metodu eklenirse başarısız olur.

---

## Bölüm 6 – Multi-tenancy ve veri izolasyonu

**İlke:** "Hangi şirket?" sorusunun cevabı istekten değil, sunucunun imzaladığı token'dan gelir. Ön yüzün gönderdiği şirket UUID'sine **güvenilmez**; gövdede veya adreste gönderilse de yok sayılır (`createUser_companyAndCreatorInBody_areIgnoredAndJwtValuesAreUsed` testi).

### Katman katman koruma

1. **Yetki sorgusu:** `decide`, kullanıcının token'daki şirkete ait olduğunu da kontrol eder.
2. **Repository sorguları** şirketi koşul olarak alır:
   - `UserRepository.findByUuidAndCompany_Uuid(uuid, companyUuid)`
   - `RoleRepository.findAllByCompany_Uuid(companyUuid, pageable)`
   - `AuditLogRepository.findAllByCompanyUuid(companyUuid, pageable)`
   - Kullanıcı listesi, `UserServiceImpl.getUsers` içindeki zorunlu şirket filtresi
3. **Veritabanı:** Bileşik yabancı anahtarlar, kod hatalı olsa bile şirketler arası bağlantıyı reddeder.

### Başka şirketin UUID'si gönderilirse

| Durum | Cevap |
|---|---|
| Başka şirketin kullanıcısı veya rolü okunur, değiştirilir, silinir | 404 (kaydın varlığı da belli edilmez) |
| Kullanıcıya başka şirketin rolü atanır | 400 |
| Başka şirketin rolüne veya kullanıcısına izin verilir | 404 |

Not: Rol atamada var olmayan rol 404, başka şirketin rolü 400 döner. Bu fark, bilinen bir UUID'nin başka bir şirkette rol olduğunu belli eder. UUID'ler tahmin edilemediği için etkisi düşüktür.

### Bileşik yabancı anahtarlar

| Kısıt | Garanti |
|---|---|
| `fk_users_company_role` | Kullanıcının rolü kendi şirketindendir |
| `fk_users_company_created_by` | Oluşturan kişi aynı şirkettendir |
| `fk_role_permissions_role` | Rol izni, rolün şirketine aittir |
| `fk_user_permissions_user` | Kişisel izin, kullanıcının şirketine aittir |
| `fk_audit_logs_actor` | İşlemi yapan, kaydın şirketindendir |

`permissions` tablosu şirkete ait değildir; bütün sistemin ortak ve API'den değiştirilemeyen kataloğudur.

### Sınırlama

Şirket filtresi her sorguda geliştirici tarafından yazılır; otomatik bir filtre (Hibernate `@TenantId`, PostgreSQL satır güvenliği) yoktur. İncelenen kodda eksik filtre bulunmadı, ama yeni modüllerde unutulma riski vardır.

---

## Bölüm 7 – Audit log

### Olayların tam listesi (`AuditAction`)

| Olay | Ne zaman? | Ayrıntıda ne yazar? |
|---|---|---|
| `COMPANY_UPDATED` | Şirket bilgisi değişince | Değişen alan adları |
| `COMPANY_DEACTIVATED`, `COMPANY_ACTIVATED` | Durum değişince | – |
| `USER_CREATED` | Kullanıcı oluşunca (kayıttaki sahip dahil) | Rol |
| `USER_UPDATED` | Kullanıcı adı veya parola değişince (kendi parolası dahil) | Hangisinin değiştiği |
| `USER_ROLE_CHANGED` | Rol değişince | Eski ve yeni rol |
| `USER_DEACTIVATED`, `USER_ACTIVATED` | Durum değişince | – |
| `USER_PERMISSIONS_CHANGED` | Kişisel izin değişince | Önceki ve sonraki GRANT/DENY |
| `ROLE_CREATED`, `ROLE_DELETED` | Rol oluşunca, silinince | Rol adı |
| `ROLE_UPDATED` | Rol adı değişince | Eski ve yeni ad |
| `ROLE_PERMISSIONS_CHANGED` | Rol izni değişince | Eklenen ve kaldırılan izinler |

**Kaydedilmeyenler:** Başarılı ve başarısız girişler, 429 ile engellenen denemeler, 403 alan istekler, okuma işlemleri ve başarısız işlemler. Şirket oluşturmanın kendi olayı yoktur; kayıttaki rol ve sahip oluşturma olaylarından anlaşılır.

### Nasıl çalışır?

- Kaydı, işlemi yapan service `AuditLogService.record` ile oluşturur. (Kodda `AuditService` adında bir sınıf yoktur.)
- `AuditLogRepository` yalnızca ekleme ve şirkete göre listeleme sunar; silme ve güncelleme metodu yoktur.
- **İşlemi yapan ve şirket** JWT'den gelir. Şirket kaydında giriş yapmış kimse olmadığı için işlemi yapan boştur.
- **IP**, bağlantının adresidir; proxy ayarı yapılmışsa Tomcat'in doğruladığı istemci adresidir.
- **Transaction:** `MANDATORY` ayarıyla yalnızca işlemin transaction'ı içinde yazılabilir. İşlem geri alınırsa kayıt, kayıt yazılamazsa işlem geri alınır. İki yön de test edilmiştir.
- **DB trigger'ı** (`trg_audit_logs_immutable`) satır bazında `UPDATE` ve `DELETE`'i reddeder. `TRUNCATE`'i ve tablo sahibinin trigger'ı kaldırmasını **engellemez**.
- **Yazılmayan bilgiler:** Parola, parola özeti, token, e-posta, telefon ve kullanıcı adı değerleri. Rol adları yazılır.

---

## Bölüm 8 – Database mimarisi

### Migration durumu

| Sürüm | Ne yapar? | Geliştirme DB'si |
|---|---|---|
| V1 | `companies` | Uygulandı |
| V2 | `roles` | Uygulandı |
| V3 | `users` | Uygulandı |
| V4 | `portal_address` kolonu | Uygulandı |
| V5 | Eski `owner` rol adlarını `OWNER` yapar | Uygulandı |
| V6 | İzin tabloları, 17 izin, mevcut `OWNER` rollerine tüm izinler | **Bekliyor** |
| V7 | `audit_logs` ve değişiklik engeli | **Bekliyor** |
| V8 | Harf duyarsız benzersizlik, `created_by` şirket sınırı, indeksler | **Bekliyor** |
| V9 | `users.token_version` kolonu (varsayılan 0) | **Bekliyor** |

Durum `flyway_schema_history` tablosundan okundu (PostgreSQL 18.4). Üretim ortamı hakkında bilgi yoktur.

**Bekleyen migration'lar için doğrulama** (geliştirme veritabanına yazılmadı):

| Kontrol | Sonuç |
|---|---|
| V8'i durduracak çakışma (kullanıcı adı, rol adı, şirket dışı `created_by`) | 0 |
| V6–V9, verinin geçici kopyasında | Dördü de başarılı |
| Eski kolonlardaki şirket (8), rol (11) ve kullanıcı (8) verisi, önce ve sonra | Birebir aynı |
| 17 izne sahip `OWNER` rolü | 8 / 8 |
| Geçersiz kısıt veya indeks | 0 |

**Uygulamadan önce yedek alın.** Uygulama açılırken bekleyen migration'ları onay sormadan çalıştırır ve Flyway'de otomatik geri alma yoktur. Örnek: `pg_dump -h localhost -U <kullanıcı> -Fc -f masera-pos-v5.dump masera-pos`

### İlişkiler

```mermaid
erDiagram
    companies ||--o{ roles : "sahiptir"
    companies ||--o{ users : "sahiptir"
    companies ||--o{ audit_logs : "sahiptir"
    roles ||--o{ users : "atanır"
    users |o--o{ users : "oluşturur"
    roles ||--o{ role_permissions : ""
    permissions ||--o{ role_permissions : ""
    users ||--o{ user_permissions : ""
    permissions ||--o{ user_permissions : ""
    users |o--o{ audit_logs : "yapar"

    companies {
        uuid uuid PK
        varchar company_name
        varchar contact_email UK
        varchar phone UK
        uuid portal_address UK
        boolean is_active
    }
    roles {
        uuid uuid PK
        uuid company_id FK
        varchar name
    }
    users {
        uuid uuid PK
        uuid company_id FK
        uuid role_id FK
        uuid created_by FK
        varchar username
        varchar password
        int token_version
        boolean is_active
    }
    permissions {
        uuid uuid PK
        varchar code UK
        varchar module
    }
    role_permissions {
        uuid role_id PK
        uuid permission_id PK
        uuid company_id FK
    }
    user_permissions {
        uuid user_id PK
        uuid permission_id PK
        uuid company_id FK
        varchar effect
    }
    audit_logs {
        uuid uuid PK
        uuid company_id FK
        uuid actor_user_id FK
        varchar action
        varchar entity_type
        uuid entity_id
    }
```

### Tablolar

#### `companies`

- **Amaç:** İşletme (tenant) kaydı
- **Kolonlar:** `uuid`, `company_name` (50), `contact_email` (50), `phone` (13, boş olabilir), `portal_address`, `is_active`, `created_at`, `updated_at`
- **PK:** `uuid` · **FK:** Yok
- **Unique:** `contact_email`, `phone`, `portal_address`
- **Index:** Yalnızca PK ve unique indeksleri
- **Tenant:** Tenant'ın kendisi
- **Soft delete:** Var (`is_active = false`)

#### `roles`

- **Amaç:** Şirketin görev tanımları
- **Kolonlar:** `uuid`, `company_id`, `name` (50)
- **PK:** `uuid` · **FK:** `company_id` → `companies`
- **Unique:** `(company_id, name)`, harf duyarsız `uk_roles_company_name_ci`, `(company_id, uuid)`
- **Index:** PK ve unique indeksleri
- **Tenant:** `company_id`
- **Soft delete:** Yok; kullanılmayan rol gerçekten silinir

#### `users`

- **Amaç:** Sahip ve personel hesapları
- **Kolonlar:** `uuid`, `company_id`, `username` (50), `password` (100, BCrypt), `token_version`, `role_id`, `created_by` (boş olabilir), `is_active`, `created_at`, `updated_at`
- **PK:** `uuid`
- **FK:** `company_id` → `companies`; `(company_id, role_id)` → `roles`; `(company_id, created_by)` → `users`
- **Unique:** `(company_id, username)`, harf duyarsız `uk_users_company_username_ci`, `(company_id, uuid)`
- **Index:** `(company_id, role_id)`, `role_id`, `(company_id, created_by)`
- **Tenant:** `company_id`
- **Soft delete:** Var

#### `permissions`

- **Amaç:** Sistemin izin kataloğu
- **Kolonlar:** `uuid`, `code` (60), `description` (200), `module` (30), `created_at`
- **PK:** `uuid` · **FK:** Yok · **Unique:** `code`
- **Index:** PK ve unique indeksi
- **Tenant:** Yok, ortaktır
- **Soft delete:** Yok; yalnızca migration ile değişir

#### `role_permissions`

- **Amaç:** Rolün izinleri
- **Kolonlar:** `role_id`, `permission_id`, `company_id`
- **PK:** `(role_id, permission_id)`
- **FK:** `(company_id, role_id)` → `roles` (rolle birlikte silinir); `permission_id` → `permissions`
- **Unique:** PK
- **Index:** `(company_id, role_id)`, `permission_id`
- **Tenant:** `company_id`
- **Soft delete:** Yok

#### `user_permissions`

- **Amaç:** Kişiye özel izin veya yasak
- **Kolonlar:** `user_id`, `permission_id`, `company_id`, `effect` (yalnızca `GRANT` veya `DENY`)
- **PK:** `(user_id, permission_id)`
- **FK:** `(company_id, user_id)` → `users`; `permission_id` → `permissions`
- **Unique:** PK
- **Index:** `(company_id, user_id)`, `permission_id`
- **Tenant:** `company_id`
- **Soft delete:** Yok

#### `audit_logs`

- **Amaç:** Kritik işlem geçmişi
- **Kolonlar:** `uuid`, `company_id`, `actor_user_id` (boş olabilir), `action` (50), `entity_type` (30), `entity_id`, `details` (metin), `ip_address` (45), `created_at`
- **PK:** `uuid`
- **FK:** `company_id` → `companies`; `(company_id, actor_user_id)` → `users`
- **Unique:** Yalnızca PK
- **Index:** `(company_id, created_at DESC)`, `(company_id, entity_type, entity_id)`, `(company_id, actor_user_id)`
- **Tenant:** `company_id`
- **Soft delete:** Yok; güncelleme ve silme engellidir. Eski kayıtlar için saklama süresi tanımlı değildir.

**Şirket başına tek sahip** kuralı service katmanındadır; veritabanında buna özel kısıt yoktur. Geliştirme DB'sindeki 8 şirketin her birinde tam bir sahip vardır.

---

## Bölüm 9 – API endpoint kataloğu

24 API endpoint'i ve sağlık kontrolü vardır. Tablo gerçek controller eşlemelerinden çıkarıldı.

| Method | URL | Açıklama | Authentication | Gerekli Permission | Başarılı HTTP kodu |
|---|---|---|---|---|---|
| POST | `/api/auth/login` | Giriş | Hayır | – | 200 |
| PUT | `/api/auth/password` | Kendi parolasını değiştir | Evet | – (aktif hesap yeterli) | 204 |
| POST | `/api/companies` | Şirket kaydı | Hayır | – | 201 |
| GET | `/api/companies/me` | Kendi şirketi | Evet | `COMPANY_READ` | 200 |
| PUT | `/api/companies` | Şirketi güncelle | Evet | `COMPANY_UPDATE`; e-posta için ayrıca sahip olmak | 200 |
| DELETE | `/api/companies` | Şirketi pasifleştir | Evet | `COMPANY_DEACTIVATE` | 204 |
| PATCH | `/api/companies/activate` | Şirketi aktifleştir | Evet | `COMPANY_ACTIVATE` | 200 |
| POST | `/api/users` | Kullanıcı oluştur | Evet | `USER_CREATE` | 201 |
| GET | `/api/users` | Kullanıcı listesi | Evet | `USER_READ` | 200 |
| GET | `/api/users/{uuid}` | Kullanıcı detayı | Evet | `USER_READ` | 200 |
| PUT | `/api/users/{uuid}` | Kullanıcı güncelle | Evet | `USER_UPDATE` | 200 |
| DELETE | `/api/users/{uuid}` | Kullanıcı pasifleştir | Evet | `USER_DEACTIVATE` | 204 |
| PATCH | `/api/users/{uuid}/activate` | Kullanıcı aktifleştir | Evet | `USER_ACTIVATE` | 200 |
| GET | `/api/users/{uuid}/permissions` | Kullanıcının izinleri | Evet | `USER_READ` | 200 |
| PUT | `/api/users/{uuid}/permissions` | Kişisel izinleri değiştir | Evet | `USER_PERMISSION_MANAGE` | 200 |
| POST | `/api/roles` | Rol oluştur | Evet | `ROLE_CREATE` | 201 |
| GET | `/api/roles` | Rol listesi | Evet | `ROLE_READ` | 200 |
| GET | `/api/roles/{uuid}` | Rol detayı | Evet | `ROLE_READ` | 200 |
| PUT | `/api/roles/{uuid}` | Rol adını değiştir | Evet | `ROLE_UPDATE` | 200 |
| DELETE | `/api/roles/{uuid}` | Rol sil | Evet | `ROLE_DELETE` | 204 |
| GET | `/api/roles/{uuid}/permissions` | Rolün izinleri | Evet | `ROLE_READ` | 200 |
| PUT | `/api/roles/{uuid}/permissions` | Rol izinlerini değiştir | Evet | `ROLE_PERMISSION_MANAGE` | 200 |
| GET | `/api/permissions` | İzin kataloğu | Evet | `PERMISSION_READ` | 200 |
| GET | `/api/audit-logs` | İşlem kayıtları | Evet | `AUDIT_READ` | 200 |
| GET | `/actuator/health` | Sağlık durumu (`/liveness`, `/readiness` dahil) | Hayır | – | 200 |

Kendi parolasını değiştirme dışında, giriş gerektiren her API endpoint'i bir izin gerektirir.

### Sayfalama, sıralama ve filtreleme

| Endpoint | Sayfalama | Sıralama alanları | Filtre |
|---|---|---|---|
| `GET /api/users` | Evet, 20 | `username` (varsayılan), `isActive`, `createdAt`, `updatedAt` | `isActive` |
| `GET /api/roles` | Evet, 20 | `name` | Yok |
| `GET /api/audit-logs` | Evet, 20 | `createdAt` (varsayılan, yeniden eskiye), `action` | Yok |

Kullanım: `?page=0&size=20&sort=username,desc`. Başka alanla sıralama 400 döner. Sayfa boyutu için projeye özel üst sınır yoktur; Spring varsayılanı geçerlidir.

### DTO'lar ve doğrulama

| Request DTO | Kurallar | Response DTO |
|---|---|---|
| `LoginRequest` | `identifier` ve `password` zorunlu | `LoginResponse` |
| `ChangePasswordRequest` | `currentPassword` zorunlu, en çok 72 bayt; `newPassword` 8–72 karakter ve en çok 72 bayt | – |
| `CreateCompanyRequest` | Ad 3–50; geçerli e-posta, en çok 50; parola 8–72 karakter ve en çok 72 bayt; telefon isteğe bağlı, 10–12 rakam, başında `+` olabilir | `CompanyResponse` |
| `UpdateCompanyRequest` | Aynı kurallar, parola yok | `CompanyResponse` |
| `CreateUserRequest` | Kullanıcı adı 3–50; parola 8–72 karakter ve en çok 72 bayt; `roleUuid` zorunlu | `UserResponse` |
| `UpdateUserRequest` | Aynı kurallar, parola isteğe bağlı | `UserResponse` |
| `CreateRoleRequest`, `UpdateRoleRequest` | Ad 2–50 | `RoleResponse` |
| `RolePermissionsRequest` | `permissions` zorunlu, boş liste olabilir | `RolePermissionsResponse` |
| `UserPermissionsRequest` | `grants` ve `denies` zorunlu, boş liste olabilir | `UserPermissionsResponse` |
| – | – | `PermissionResponse`, `AuditLogResponse` |

---

## Bölüm 10 – Validation ve exception mimarisi

### Doğrulama

- **Bean Validation:** Kurallar DTO alanlarında anotasyondur (`@NotBlank`, `@Size`, `@Email`, `@Pattern`, `@NotNull`).
- **Özel anotasyon:** `@MaxUtf8Bytes`, metnin bayt uzunluğunu sınırlar.
- **Sıralama:** `AllowedSortProperties` yalnızca izinli alanları kabul eder.
- **Parola:** 8–72 karakter ve en çok 72 bayt. Büyük harf, rakam veya yaygın parola kontrolü yoktur.
- **72 bayt sınırı:** BCrypt daha uzununu işleyemez ve Türkçe harfler 2 bayttır. Kayıtta uzun parola 400, girişte sıradan bir 401 alır.
- **E-posta:** `EmailNormalizer` yazarken ve ararken aynı dönüşümü yapar (kırpma, küçük harf, `Locale.ROOT`).
- **Kullanıcı adı benzersizliği:** Önce service kontrol eder. Aynı anda gelen isteklerde son sözü veritabanındaki harf duyarsız benzersiz indeks söyler; kaybeden 409 alır.

### Hata cevabı

```json
{
  "message": "Doğrulama hatası.",
  "timestamp": "2026-12-18T11:41:32Z",
  "status": 400,
  "error": "Bad Request",
  "path": "/api/users",
  "validationErrors": [{"field": "username", "message": "Kullanıcı adı boş olamaz."}]
}
```

`validationErrors` yalnızca doğrulama hatalarında bulunur.

### HTTP kodları ve exception sınıfları

| Kod | Ne zaman? | Özel sınıflar |
|---|---|---|
| 400 | Hatalı veri, izin kodu, sıralama veya rol | `InvalidUserRoleException`, `InvalidCreatorException`, `InvalidCurrentPasswordException`, `UnknownPermissionException`, `ConflictingPermissionException`, `InvalidSortPropertyException` |
| 401 | Kimlik geçersiz | Spring'in `AuthenticationException` türleri |
| 403 | İzin yok | Spring'in `AccessDeniedException` sınıfı |
| 404 | Kayıt yok veya başka şirkete ait | `CompanyNotFoundException`, `RoleNotFoundException`, `RoleCompanyNotFoundException`, `UserNotFoundException`, `UserCompanyNotFoundException`, `UserRoleNotFoundException` |
| 405, 415 | Yanlış HTTP metodu veya içerik türü | Spring |
| 409 | Çakışma veya korunan kayıt | `CompanyAlreadyExistsException`, `DuplicateRoleNameException`, `DuplicateUsernameException`, `RoleInUseException`, `SelfDeactivationException`, `SelfPasswordUpdateException`, `PermissionSelfLockoutException`, `OwnerProtectedException` |
| 429 | Çok fazla başarısız giriş | `TooManyLoginAttemptsException` |
| 500 | Beklenmeyen hata | Ayrıntı loga yazılır, istemciye genel mesaj gider |

---

## Bölüm 11 – Test altyapısı

**Son çalıştırma:** `mvn clean test`, 18 Aralık 2026 → **456 test, 0 hata, 0 atlanan**.

| Tür | Sayı | Sınıflar |
|---|---|---|
| Unit | 110 | `UserServiceImplTest` (38), `CompanyServiceImplTest` (20), `RoleServiceImplTest` (14), `CurrentUserServiceTest` (11), `LoginRateLimiterTest` (8), `JwtConfigTest` (6), `AllowedSortPropertiesTest` (6), `MaxUtf8BytesValidatorTest` (6), `AuthenticationServiceTest` (1) |
| Repository (gerçek DB) | 59 | `UserRepositoryTest` (25), `CompanyRepositoryTest` (19), `RoleRepositoryTest` (15) |
| Uçtan uca integration | 287 | `UserControllerIntegrationTest` (68), `CompanyControllerIntegrationTest` (57), `RoleControllerIntegrationTest` (36), `PermissionIntegrationTest` (24), `AuthenticationIntegrationTest` (22), `CompanyUserRoleRelationshipIntegrationTest` (9), `AuditLogIntegrationTest` (6), `OwnerProtectionIntegrationTest` (6), `LoginRateLimitIntegrationTest` (6), `InfrastructureIntegrationTest` (3), `PrivilegeReductionIntegrationTest` (10), `AuditFailureRollbackIntegrationTest` (7), `ChangeOwnPasswordIntegrationTest` (7), `PasswordChangeTokenInvalidationIntegrationTest` (7), `UserManagementBoundaryIntegrationTest` (6), `PasswordTakeoverProtectionIntegrationTest` (5), `CompanyEmailProtectionIntegrationTest` (4), `ConcurrentUsernameIntegrationTest` (1), `ForwardedHeaderIgnoredIntegrationTest` (1), `TrustedProxyIntegrationTest` (1), `MaseraPosApplicationTests` (1) |

- **Veritabanı:** Gerçek PostgreSQL, ayrı `masera-pos-test` veritabanı. Şemayı Flyway kurar; tablolar her integration testinden önce ve sonra temizlenir.
- **JWT:** `AuthenticationIntegrationTest`, `ChangeOwnPasswordIntegrationTest` ve `PasswordChangeTokenInvalidationIntegrationTest` gerçek girişten alınan token'ı kullanır. Diğer integration testlerinin çoğu kimliği test aracıyla verir, yani imza doğrulamasını atlar.

| Alan | Kapsam |
|---|---|
| Tenant izolasyonu | Başka şirketin kullanıcı, rol, izin ve audit kaydına erişim; DB kısıtları |
| İzinler | Her korunan endpoint'te 403, GRANT/DENY, anında etki, yetki yükseltme |
| Audit | Kayıt oluşması, iki yönlü geri alma, hassas veri, değiştirilemezlik |
| OWNER | Sahip ve tam yetkili başka yönetici ile değiştirme denemeleri |
| Parola | Kendi parolasını değiştirme, eski token'ların düşmesi, eşzamanlı değişiklik, geri alma |
| Yönetim sınırı | Daha yetkili personeli güncelleme, pasifleştirme, aktifleştirme ve yetkisini azaltma, GRANT/DENY, rol düşürerek aşma denemesi |
| Şirket e-postası | Tam yetkili yönetici değiştiremez, sahip değiştirir; eşzamanlı güncelleme, geri alma |
| Giriş sınırı | Sahip ve personel, sayaç sıfırlama, hesap ve IP değiştirme, paralel istek, sahte IP başlığı |

**Eksik alanlar:**

- Yük ve performans testi
- Arayüz ve gerçek istemci testi
- Test kapsamı (coverage) ölçümü; oran **bilinmiyor**
- Testleri otomatik çalıştıran CI

---

## Bölüm 12 – Proje teknolojileri ve yapısı

| Teknoloji | Sürüm |
|---|---|
| Java | 21 |
| Spring Boot | 4.2.0 |
| Spring Framework (Web MVC) | 7.1.0 |
| Spring Security | 7.2.0 |
| Spring Data JPA | 4.2.0 |
| Hibernate ORM / Validator | 7.4.15 / 9.1.6 |
| PostgreSQL (geliştirme) / JDBC sürücüsü | 18.4 / 42.7.14 |
| Flyway | 12.11.0 |
| Tomcat | 11.0.27 |
| HikariCP | 7.1.0 |
| Nimbus JOSE JWT | 10.9.1 |
| Jackson | 3.1.8 |
| MapStruct | 1.5.5 |
| Maven | 3.9.12 |
| Lombok | Spring Boot'un yönettiği sürüm |

### Paketler (`com.maserapos`, 93 ana Java dosyası)

| Paket | Sorumluluk |
|---|---|
| `company`, `user`, `role` | İş modülleri |
| `permission` | İzin kataloğu, atama ve yetki kararı |
| `audit` | İşlem kayıtları |
| `security` | Giriş, JWT, filtreler, giriş sınırı |
| `validation`, `exception`, `logging` | Ortak altyapı |

### Katmanlar

| Katman | Görev |
|---|---|
| Controller | HTTP isteğini alır, izni ister, service'i çağırır |
| DTO | Dışarıyla alınıp verilen veri; parola özeti gibi alanlar burada yer almaz |
| Service / ServiceImpl | İş kuralları ve transaction. Eski modüllerde arayüz ve uygulama ayrıdır; `permission` ve `audit` tek sınıf kullanır |
| Repository | Veritabanı sorguları |
| Entity | Tablonun Java karşılığı |
| Mapper | Entity'yi DTO'ya çevirir (MapStruct) |

**Modüler monolith:** Tek uygulama olarak çalışır, kod modüllere ayrılmıştır. Bugünkü ölçek için uygundur. Modül sınırları kesin değildir: `user`, `role`, `permission` ve `security` birbirinin repository'lerine doğrudan erişir ve sınırları denetleyen bir test yoktur.

---

## Bölüm 13 – Henüz geliştirilmeyen özellikler

| Özellik | Durum | Dokümanda? | Kodda? | Bağımlı olduğu altyapı |
|---|---|---|---|---|
| Masa yönetimi | Henüz yok | Evet | Hayır | Mevcut tenant ve izin yapısı |
| Adisyon / sipariş | Henüz yok | Evet | Hayır | Masa, ürün ve menü |
| Mutfak ekranı | Henüz yok | Evet | Hayır | Sipariş, hazırlık istasyonu, anlık bildirim |
| Ödeme yönetimi | Henüz yok | Evet | Hayır | Adisyon |
| Stok yönetimi | Henüz yok | Evet | Hayır | Ürün |
| Reçete yönetimi | Henüz yok | Evet | Hayır | Ürün ve stok |
| Şube yönetimi | Henüz yok | Evet, MVP sonrası | Hayır | Tenant modelinin genişletilmesi |
| Offline-first çalışma | Henüz yok | Evet, teknoloji TBD | Hayır | İstemci uygulaması, yerel depolama |
| Senkronizasyon | Henüz yok | Evet | Hayır | Tekrar gönderime dayanıklı API, çakışma kuralları |
| Refresh token | Henüz yok | Hayır | Hayır | Token saklama ve iptal |
| Session management | **Kısmen** | Evet, genel ifade | Giriş, süre, pasifleştirme ve parola değişince bütün token'ların düşmesi var; oturum listesi, çıkış ve tek oturumu iptal yok | Refresh token |
| E-posta doğrulama | Henüz yok | Hayır | Hayır | E-posta gönderim servisi |
| Super admin / platform yönetimi | Henüz yok | Hayır | Hayır | Tenant dışı ayrı kimlik ve izinler |
| Raporlama | Henüz yok | Evet | Hayır | Sipariş ve ödeme verisi |
| Fiş / yazıcı | Henüz yok | Hayır | Hayır | Sipariş, ödeme, yerel cihaz erişimi |

Dokümanda olup kodda bulunmayan diğerleri: ürün ve menü, müşteri ve sadakat, vardiya, abonelik, personel adı ve soyadı, ilk girişte parola değiştirme.

### Dokümantasyon ile kod arasındaki farklar

- `BUSINESS_RULES.md` 1.2/2 personelin ad ve soyadını ister; `users` tablosunda yoktur.
- `BUSINESS_RULES.md` 1.2/10 ilk girişte geçici parolanın değiştirilmesini ister; yoktur.
- `docs/database/Diagram.png` eski tasarımdır: `id` ve `email` adlarını kullanır; `portal_address`, `phone`, `effect`, `audit_logs` ve izin tablolarındaki `company_id` yer almaz.
- Arayüz, barındırma, yedekleme ve offline teknolojileri dokümanda da kararlaştırılmamıştır.

---

## Bölüm 14 – Güvenlik ve teknik riskler

Bu bölümdeki riskler kod incelemesinin sonucudur. Gerçekleşmiş bir saldırı bilgisi yoktur.

### 14.1 Çözülmüş riskler

| Konu | Önceki durum | Mevcut koruma |
|---|---|---|
| Yetkilendirme eksikliği | Her giriş yapan her şeyi yapabiliyordu | Her endpoint'te DB tabanlı izin |
| OWNER hesabı | Değiştirilebiliyor ve pasifleştirilebiliyordu | Service katmanında koruma |
| Brute force | Sınırsız deneme | Üç katmanlı sınır |
| Pasif hesabın token'ı | 15 dakika daha çalışıyordu | Sonraki istekte 401 |
| Eşzamanlı aynı kullanıcı adı | Harf farkıyla çift kayıt oluşabiliyordu | Benzersiz indeks |
| R1 – Daha yetkili personelin hesabı | `USER_UPDATE` ile parolası değiştirilip ele geçirilebiliyor, adı ve rolü değiştirilebiliyor, `USER_DEACTIVATE` ile pasifleştirilebiliyordu | Hedefin etkin izinlerinin hepsi işlemi yapanda olmalı |
| R2 – Sahibin parolası (değiştirme kısmı) | Sahip parolasını değiştiremiyordu | `PUT /api/auth/password` |
| R4 – Sahibin giriş e-postası | `COMPANY_UPDATE` izni yetiyordu | Yalnızca sahip değiştirebilir |
| R5 – Parola değişince token | Eski token süresi dolana kadar çalışıyordu | `token_version`; sonraki istekte 401 |
| R10 – Yetki azaltarak sınırı aşma | Daha yetkili personele DENY eklenip veya rolünden izin kaldırılıp hesabı sonra yönetilebiliyordu | Yetki azaltmada da aynı karşılaştırma (`PermissionService`) |
| R11 – Daha yetkili personeli aktifleştirme | `USER_ACTIVATE` izni yetiyordu | Aynı karşılaştırma (`UserServiceImpl.activateUser`) |
| Mevcut parolayı doğrulamadan değiştirme | Kendi parolası `PUT /api/users/{uuid}` ile değiştirilebiliyordu | 409 |
| Eşzamanlı güncelleme | Bir güncelleme, aynı anda değişen parolayı veya e-postayı eskisiyle ezebiliyordu | `User` ve `Company` yalnızca değişen kolonları yazar |
| Zayıf JWT anahtarı | Fark edilmiyordu | Uygulama açılmaz |
| Loglarda kişisel veri | DB hatası telefon veya e-posta yazabiliyordu | Sürücü satır değerlerini eklemez |

### 14.2 Kalan riskler: gerçek bulgular

Çözülen R1, R4, R5, R10 ve R11 yukarıdaki tabloya taşındı; numaralar değiştirilmedi.

| No | Konu | Seviye | Mevcut koruma | Kalan açık | Önerilen aksiyon |
|---|---|---|---|---|---|
| R2 | Unutulan sahip parolası | **Yüksek** | Sahip, mevcut parolasını biliyorsa değiştirebilir | Unutursa veya parolasını ele geçiren biri değiştirirse API'de çözüm yoktur | E-postayla sıfırlama; öncesinde e-posta doğrulaması |
| R3 | Açık şirket kaydı | Orta | Doğrulama ve benzersizlik | Sınırsız sahte kayıt, başkasının e-postasını kullanma, BCrypt ile işlemciyi yorma; 409 e-postanın kayıtlı olduğunu belli eder | Kayıt sınırı ve e-posta doğrulama |
| R6 | Pasif şirket | Orta | `COMPANY_ACTIVATE` istisnası | Token bitince API'den geri açılamaz | Platform yönetimi veya destek süreci |
| R7 | Giriş kayıtları | Orta | 429 sayısı loglanır | Giriş denemeleri audit'te yoktur; saldırı sonradan incelenemez | Giriş olaylarını ayrı kaydetmek |
| R8 | Giriş sınırının bellekte olması | Düşük | Tek sunucuda yeterli | Yeniden başlatınca sıfırlanır, sunucular paylaşmaz. En az iki IP'li saldırgan bir hesabın girişini 15 dakikalık pencerelerle engelleyebilir | Çoklu sunucuya geçerken ortak depo |
| R9 | Audit bütünlüğü | Düşük | Trigger | Tablo sahibi trigger'ı kaldırabilir, `TRUNCATE` engellenmez | Uygulamaya sınırlı yetkili ayrı DB kullanıcısı |
| R12 | Yöneticinin belirlediği parola | Düşük | Yalnızca daha yetkili olmayan personel için | Yönetici personelin parolasını bilir; ilk girişte değiştirme zorunlu değildir | İş kuralı 1.2/10'u uygulamak |

### 14.3 Konu bazında değerlendirme

| Konu | Seviye | Mevcut koruma | Kalan açık | Önerilen aksiyon |
|---|---|---|---|---|
| Tenant isolation | Düşük | JWT, sorgu filtresi, bileşik FK | Filtre yeni modülde unutulabilir | Her modüle izolasyon testi; otomatik filtreyi değerlendirmek |
| IDOR (başkasının kaydına ID ile erişim) | Düşük | Şirketle birlikte arama, 404 | Bulgu yok | Aynı deseni sürdürmek |
| JWT yönetimi | Orta | Güçlü anahtar, kısa süre, her istekte DB kontrolü | Tek anahtar, kademeli değişim ve tek cihazın oturumunu kapatma yok | Anahtar değişim planı |
| SQL injection | Düşük | Bütün sorgular parametreli, sıralama izin listeli | Bulgu yok | Metin birleştirerek SQL yazmamak |
| CSRF | Düşük | Kimlik çerezde değil, `Authorization` başlığında | Token çereze taşınırsa risk doğar | Çereze geçilirse CSRF korumasını açmak |
| CORS | Düşük | Ayar yok; başka adresteki web sitesi API'yi tarayıcıdan okuyamaz | Ayrı adresteki gerçek ön yüz de çalışmaz | Yalnızca bilinen adreslere izin vermek |
| Log güvenliği | Düşük | Parola, token ve satır değerleri loglanmaz | Merkezi log ve saklama süresi yok | Canlı öncesi tanımlamak |
| Transaction yönetimi | Düşük | Service katmanında; audit aynı transaction'da | Bulgu yok | Korumak |
| Veri bütünlüğü ve eşzamanlılık | Orta | Benzersiz indeks ve FK | Sürüm kontrolü (`@Version`) yok: aynı alanı iki kişi düzenlerse son yazan kazanır | Adisyon ve stoktan önce eklemek |
| Performans | Bilinmiyor | Havuz sınırı, indeksler | Yük testi yok. Her istek ek bir yetki sorgusu yapar; girişte BCrypt sırasında DB bağlantısı tutulur | Pilot öncesi yük testi |

### 14.4 Gelecekte doğabilecek riskler

- **Offline çalışma:** Aynı siparişin iki kez kaydedilmesi ve kısa süreli token'ın kesintide yetmemesi.
- **Yeni izinler:** Yeni modül izinleri mevcut `OWNER` rollerine aynı migration'da verilmezse sahipler erişemez. API'den de ekleyemezler.
- **Proxy:** IP ayarı yapılmazsa bütün müşteriler tek IP görünür ve 30 hatalı giriş herkesi 5 dakika engeller.
- **Audit büyümesi:** Sipariş ve ödeme olayları eklenince saklama planı gerekir.

---

## Bölüm 15 – Ürünün genel olgunluk değerlendirmesi

| Başlık | Mevcut durum | Güçlü yanlar | Eksiklikler | Sonraki adım |
|---|---|---|---|---|
| Ürün kapsamı | Erken aşama | Net hedef kitle | Hiçbir POS işlevi ve arayüz yok; MVP tanımsız | MVP'yi yazılı netleştirmek |
| Backend mimarisi | Sağlam temel | Tutarlı katmanlar, sade yapı | Modül sınırları denetlenmiyor | İlk iş modülünü aynı desenle kurmak |
| Authentication | İyi | BCrypt, deneme sınırı, parola değişince token'ların düşmesi | Unutulan parola ve refresh token yok | R2 |
| Authorization | Güçlü | DB tabanlı, anında etkili, yetki karşılaştırması | Bilinen açık yok | Yeni modüllerde aynı kontrolü kullanmak |
| Tenant isolation | Güçlü | Üç katmanlı koruma | Otomatik filtre yok | Yeni modüllerde izolasyon testi |
| Database tasarımı | İyi | Bileşik FK, migration disiplini | `@Version` yok, diyagram eski | Yedek alıp V6–V9'u geliştirme DB'sine uygulamak |
| Auditability | İyi | Aynı transaction, değiştirilemez | Giriş olayları ve saklama süresi yok | R7 |
| Test kalitesi | Güçlü | 456 test, gerçek PostgreSQL | CI, yük testi ve kapsam ölçümü yok | CI kurmak |
| Operasyonel hazırlık | Zayıf | Sağlık kontrolü, istek kimliği, ortam değişkenleri | Dockerfile, CI, yedekleme, izleme ve dağıtım tanımı yok | Barındırma kararı |
| Production readiness | Hazır değil | Güvenlik temeli var | Yukarıdakilerin toplamı | Bölüm 16 yol haritası |

### Modüllerin tamamlanma durumu

"Tamamlandı", modülün bugünkü kapsamındaki işlerin çalıştığı ve test edildiği anlamına gelir.

| Modül | Durum | Dondurulabilir mi? | Bilinen eksik |
|---|---|---|---|
| Company | Tamamlandı | Evet | Kayıt hız sınırı ve e-posta doğrulama (R3), pasif şirketi sonradan açma (R6) |
| User | Tamamlandı | Evet | Ad ve soyad alanı, ilk girişte parola değiştirme (R12) |
| Role | Tamamlandı | Evet | Yok |
| Permission | Tamamlandı | Evet | Yok |
| Authentication | Tamamlandı | Evet, R2 bilinerek | Unutulan sahip parolası (R2), refresh token |
| Audit | Tamamlandı | Evet | Giriş olayları (R7), saklama süresi |

Hiçbirinde bugün için acil düzeltme gerektiren, bilinen kritik bir hata yoktur. Ancak **R2 ve R3 gerçek müşteriye açılmadan önce** bu modüllere dönmeyi gerektirir. Yeni modüllerin izin kodları ve audit olayları da `permission` ve `audit` modüllerine eklenecektir; bu beklenen bir genişlemedir.

---

## Bölüm 16 – Genel sonuç ve yol haritası

**1. Şu anda tam olarak ne yapabiliyor?** İşletme kaydı, sahip ve personel girişi, personel ve rol yönetimi, ayrıntılı izin yönetimi ve kritik işlem kaydı. Sipariş veya ödeme alamaz.

**2. Hangi kullanıcılar kullanabilir?** İşletme sahibi ve onun açtığı personel hesapları; arayüz olmadığı için yalnızca API üzerinden.

**3. Şirket oluşturulunca ne otomatik olur?** Giriş kodu (`portalAddress`), `OWNER` rolü, rolün 17 izni, `owner` kullanıcısı ve ilgili audit kayıtları oluşur.

**4. Kullanıcı nasıl oluşturulur?** Yetkili kişi önce rolü oluşturur, sonra kullanıcı adı, parola ve rolle `POST /api/users` çağırır.

**5. Yetki nasıl verilir?** Role izin verilerek (herkes için) veya kullanıcıya özel GRANT/DENY ile.

**6. İstek nasıl doğrulanır?** Token'ın imzası ve süresi kontrol edilir, sonra kullanıcı, şirket, token sürümü ve izin veritabanından okunur.

**7. Veriler şirketler arasında nasıl korunur?** Şirket yalnızca token'dan alınır, sorgular şirkete göre süzülür, veritabanı şirketler arası bağlantıyı reddeder.

**8. Hangi işlemler audit edilir?** Kullanıcı, rol, izin ve şirket değişiklikleri (Bölüm 7).

**9. Gerçek müşteriye açılabilir mi?** **Hayır.** Satılacak POS işlevi ve arayüz yok; R2 ve R3 açık, yedekleme ve dağıtım altyapısı tanımsız.

**10. En önemli eksikler neler?** POS işlevleri, arayüz, unutulan sahip parolası (R2), kayıt koruması (R3), yedekleme ve izleme.

**11. Önerilen sıra:** Önce yedek alınıp V6–V9 uygulanmalı. Sonra offline kararı verilmeli, çünkü sipariş API'sinin tasarımını belirler. Ardından ürün → masa → adisyon/sipariş → ödeme sırası izlenmeli.

### Production öncesi zorunlu işler

1. R3: Kayıt hız sınırı ve e-posta doğrulama
2. R2: Unutulan sahip parolası için sıfırlama (R3'teki doğrulamadan sonra)
3. Yedekleme ve **denenmiş** geri yükleme
4. HTTPS, güvenilir proxy ayarı, barındırma ve CI
5. Merkezi log, izleme ve uyarı
6. Pilot yüküne uygun performans testi

### MVP için gerekli işler

MVP kapsamı dokümanda kesinleşmemiştir. Aşağıdaki liste, "temel adisyon ve sipariş" hedefine dayanan öneridir:

1. MVP kapsamı ve offline yaklaşımı kararı
2. Kategori, ürün ve menü
3. Masa yönetimi
4. Adisyon ve sipariş (aynı anda düzenlemeye karşı `@Version` ile)
5. Basit mutfak ve bar ekranı
6. Ödeme ve adisyon kapatma
7. Uzun vardiyaya uygun oturum (refresh token)
8. Telefon ve tabletle çalışan arayüz

### MVP sonrası işler

- Stok ve reçete
- Raporlama
- Şube ve vardiya yönetimi
- Müşteri ve sadakat
- Platform yönetimi ve abonelik otomasyonu
- Yazıcı entegrasyonu (pilot kafe fiş istiyorsa MVP'ye alınmalıdır)
