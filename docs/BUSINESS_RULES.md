# Masera POS – İş Kuralları

**Doküman sürümü:** 0.2
**Son güncelleme:** 18 Aralık 2026
**Durum:** Taslak

Bu doküman **özelliklerin hangi kurallara göre çalıştığını** anlatır. Ürünün hangi özelliklere sahip olacağı [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) içindedir (`FR-...`, `NFR-...`).

### Durum etiketleri

| Etiket | Anlamı |
|---|---|
| **Implemented** | Tanımlanan davranışın tamamı kodda var ve otomatik testle doğrulanmış. Testi olmayan bir ayrıntı varsa satırda yazılır |
| **Partially Implemented** | Davranışın bir kısmı kodda var; eksik kısmı satırda yazılır |
| **Planned** | Ürün kapsamında, ancak kodda yok. Ayrıntılarının bir kısmı açık olabilir |
| **Not Decided** (`Karar Bekliyor`) | Kapsamı, yöntemi veya kuralı henüz kararlaştırılmamış. İki ifade aynı anlamdadır |

Etiketler iki dokümanda aynı anlamdadır. Bu dokümanda `Not Decided` yerine `Karar Bekliyor` yazılır. Test karşılıkları `PRODUCT_REQUIREMENTS.md` Bölüm 13'tedir.

### İçindekiler

1. Şirket ve tenant
2. Personel, sahip, rol ve izin
3. Giriş ve audit
4. Planlanan POS modülleri
5. Platform kuralları
6. Karar bekleyen kurallar
7. Çelişkiler, uyuşmazlıklar ve açık riskler
8. Geçmiş kararlar ve eski numaralar

### Terimler

- **Sahip:** `OWNER` rolündeki tek kullanıcı.
- **Yönetici:** İlgili izne sahip personel. Ayrı bir hesap türü değildir.
- **Daha yetkili:** İşlemi yapanda bulunmayan en az bir etkin izne sahip olan kullanıcı. Rol hiyerarşisi yoktur, yalnızca izinler karşılaştırılır.
- **Etkin izin:** Rol ve kişisel izinlerden hesaplanan sonuç (BR-PRM-06).

---

## 1. Şirket ve tenant

### 1.1 Company

| Kimlik | Kural | Durum |
|---|---|---|
| BR-COM-01 | Şirket kaydı herkese açıktır; giriş gerekmez. | Implemented |
| BR-COM-02 | Kayıt; şirketi, giriş adresini (`portalAddress`), bütün izinlere sahip `OWNER` rolünü ve `owner` kullanıcısını birlikte oluşturur. Bir adım başarısız olursa hiçbiri kalmaz. | Implemented |
| BR-COM-03 | Şirket adı 3–50 karakterdir ve benzersiz olmak zorunda değildir. | Partially Implemented: en az uzunluk aşılabiliyor (U-03) |
| BR-COM-04 | E-posta zorunlu, en çok 50 karakter ve bütün sistemde benzersizdir. Küçük harfle saklanır; hem iletişim adresi hem sahibin giriş bilgisidir. | Implemented |
| BR-COM-05 | Telefon isteğe bağlıdır; verilirse benzersizdir. 10–12 rakamdır ve başında `+` olabilir. | Implemented |
| BR-COM-06 | Şirket bilgilerini yetkili kullanıcı değiştirir. **E-postayı yalnızca sahip değiştirebilir**; başkası denerse isteğin tamamı reddedilir. | Implemented |
| BR-COM-07 | E-posta değişince sahip yeni adresle girer. Yeni adres doğrulanmaz. | Implemented |
| BR-COM-08 | Şirket silinmez, pasifleştirilir. Kullanıcıları, rolleri ve kayıtları aynen kalır. | Implemented |
| BR-COM-09 | Pasif şirkete giriş yapılamaz; açık oturumlar sonraki istekte reddedilir. Tek istisna BR-COM-10'dur. | Implemented |
| BR-COM-10 | Pasif şirketi yalnızca `COMPANY_ACTIVATE` iznine ve hâlâ geçerli bir token'a sahip kullanıcı açabilir. | Implemented |
| BR-COM-11 | Geçerli token kalmadığında pasif şirketin nasıl açılacağı. | Karar Bekliyor |
| BR-COM-12 | Kayıt hız sınırı ve e-posta doğrulama kuralları. | Karar Bekliyor |

### 1.2 Veri izolasyonu

| Kimlik | Kural | Durum |
|---|---|---|
| BR-TEN-01 | İşlemin yapılacağı şirket imzalı token'dan belirlenir. İstekte gönderilen şirket bilgisi yok sayılır. | Implemented |
| BR-TEN-02 | Kullanıcı yalnızca kendi şirketinin kayıtlarını görür ve değiştirir. Başka şirketin kaydına doğrudan erişim "bulunamadı" cevabı alır; başka şirketin rolünü atama da reddedilir. | Implemented: mevcut modüller; cevap farkı riski U-05 |
| BR-TEN-03 | Veritabanı; kullanıcı, rol, izin ve audit kayıtlarında şirketler arası bağlantıyı reddeder. | Implemented: audit kısıtının ayrı testi yok |
| BR-TEN-04 | Masa, ürün, sipariş, adisyon, ödeme ve stok kayıtları da tek bir şirkete ait olmalıdır. | Planned: tablolar henüz yok, izolasyon her modülle birlikte uygulanacak |
| BR-TEN-05 | Şubelerin veri ve yetki sınırları; bir kişinin birden fazla şirkette çalışması. | Karar Bekliyor |

---

## 2. Personel, sahip, rol ve izin

### 2.1 User

| Kimlik | Kural | Durum |
|---|---|---|
| BR-USR-01 | Personeli, `USER_CREATE` iznine sahip kullanıcı ekler. Personelin ayrıca üye olması gerekmez. | Implemented |
| BR-USR-02 | Hesap, oluşturanın şirketine bağlanır ve yalnızca o şirkette geçerlidir. | Implemented |
| BR-USR-03 | Her kullanıcının aynı şirketten tam olarak bir rolü vardır. | Implemented |
| BR-USR-04 | Kullanıcı adı 3–50 karakterdir ve şirket içinde harf büyüklüğünden bağımsız benzersizdir. Farklı şirketlerde aynı ad kullanılabilir. | Partially Implemented: en az uzunluk aşılabiliyor (U-03) |
| BR-USR-05 | Parola 8–72 karakter ve en çok 72 bayttır. Türkçe harfler birden fazla bayt sayılır. | Implemented |
| BR-USR-06 | Oluşturan kişi, atadığı rolün bütün izinlerine sahip olmalıdır. | Implemented |
| BR-USR-07 | Personelin adı ve soyadı hesap oluşturulurken kaydedilir. | **Planned: kodda ve veritabanında yok** |
| BR-USR-08 | Güncellemede kullanıcı adı ve rol gönderilir. Parola gönderilmezse değişmez. | Implemented |
| BR-USR-09 | Kullanıcı kendi parolasını personel güncelleme işlemiyle değiştiremez; BR-AUT-09 geçerlidir. | Implemented |
| BR-USR-10 | Personel silinmez, pasifleştirilir. Geçmiş kayıtları korunur ve hesap yeniden açılabilir. | Implemented |
| BR-USR-11 | Pasif personel giriş yapamaz; açık oturumu sonraki istekte reddedilir. | Implemented |
| BR-USR-12 | Kullanıcı kendi hesabını pasifleştiremez. | Implemented |
| BR-USR-13 | Bir personeli güncellemek, rolünü veya parolasını değiştirmek, pasifleştirmek ya da **aktifleştirmek (R11)** için onun bütün etkin izinlerine sahip olmak gerekir. Değişiklikten önceki izinler esas alınır. | Implemented |
| BR-USR-14 | Personel, kendisine verilen geçici parolayı ilk girişte değiştirir. | **Planned: kodda yok** |
| BR-USR-15 | Parola karmaşıklığı, yaygın parola ve eski parolayı yeniden kullanma kuralları. | Karar Bekliyor: bugün yalnızca uzunluk denetlenir |

### 2.2 Sahip korumaları

| Kimlik | Kural | Durum |
|---|---|---|
| BR-OWN-01 | Her şirketin tek sahibi vardır. Sahip yalnızca şirket kaydında oluşur. | Implemented: uygulama denetler, veritabanında ayrı kısıt yoktur |
| BR-OWN-02 | `OWNER` rolü personele atanamaz, ikinci kez oluşturulamaz, yeniden adlandırılamaz ve silinemez. | Implemented |
| BR-OWN-03 | Sahibin hesabı personel işlemleriyle güncellenemez ve pasifleştirilemez. Bu, sahibin kendisi için de geçerlidir. | Implemented |
| BR-OWN-04 | Sahibin rol izinleri ve kişisel izinleri değiştirilemez. | Implemented |
| BR-OWN-05 | Sahip kendi parolasını (BR-AUT-09) ve şirket e-postasını (BR-COM-06) değiştirebilir. | Implemented |
| BR-OWN-06 | Sahipliğin başka birine devri. | Karar Bekliyor |

### 2.3 Role

| Kimlik | Kural | Durum |
|---|---|---|
| BR-ROL-01 | Rolleri işletme tanımlar; garson veya kasiyer gibi hazır roller gelmez. | Implemented |
| BR-ROL-02 | Rol adı 2–50 karakterdir ve şirket içinde harf büyüklüğünden bağımsız benzersizdir. | Partially Implemented: en az uzunluk aşılabiliyor (U-03) |
| BR-ROL-03 | Yeni rol izinsiz başlar. | Implemented |
| BR-ROL-04 | Kullanıcısı olan rol silinemez. Pasif kullanıcılar da sayılır. | Implemented: pasif kullanıcı durumu için ayrı test yok |
| BR-ROL-05 | Rol silme kalıcıdır; rolün izin atamaları da silinir. | Implemented |
| BR-ROL-06 | Rol adı değişince bağlı bütün kullanıcılarda yeni ad görünür. | Implemented |
| BR-ROL-07 | Rol ekleme, adlandırma ve silme ilgili role işlemi iznini gerektirir. Adlandırma ve silmede, işlemi yapanla rolün izinleri karşılaştırılmaz. | Implemented: karşılaştırma yapılmadığına dair test yok; kuralın geleceği K-09 |

### 2.4 Permission

| Kimlik | Kural | Durum |
|---|---|---|
| BR-PRM-01 | İzin kataloğu bütün şirketlerde ortaktır; API'den değiştirilemez, yalnızca veritabanı migration'ı ile genişler. | Implemented |
| BR-PRM-02 | Rol izinleri kaydedilirken gönderilen liste eskisinin yerine geçer. Roldeki herkes etkilenir. | Implemented |
| BR-PRM-03 | Kullanıcıya özel `GRANT` ek izin, `DENY` yasaktır. | Implemented |
| BR-PRM-04 | Aynı izin aynı kişiye hem `GRANT` hem `DENY` olarak verilemez. | Implemented |
| BR-PRM-05 | Kişisel izinler kaydedilirken gönderilen listeler eskilerinin yerine geçer. Rol izinleri değişmez. | Implemented |
| BR-PRM-06 | **Etkin izinler = (rol izinleri ∪ GRANT) − DENY.** DENY her zaman üstündür. | Implemented |
| BR-PRM-07 | İzin değişikliği sonraki istekte geçerli olur; yeniden giriş gerekmez. | Implemented |
| BR-PRM-08 | Kimse kendisinde olmayan izni veremez, bu izne ait DENY'ı kaldıramaz ve bu izni içeren rolü atayamaz. | Implemented |
| BR-PRM-09 | **(R10)** Yeni DENY eklemek veya GRANT kaldırmak için hedefin bütün etkin izinlerine sahip olmak gerekir. | Implemented |
| BR-PRM-10 | **(R10)** Rolden izin kaldırınca yetkisi azalacak her kullanıcı, pasifler dahil, denetlenir. Biri bile daha yetkiliyse isteğin tamamı reddedilir. | Implemented |
| BR-PRM-11 | Daha yetkili kişiye, işlemi yapanın sahip olduğu bir izin eklenebilir; bu, yetki azaltma değildir. | Implemented |
| BR-PRM-12 | Kullanıcı kendi izin yönetimi yetkisini (`ROLE_PERMISSION_MANAGE`, `USER_PERMISSION_MANAGE`) kaldıramaz. | **Partially Implemented**: yalnızca işlemin dayandığı izin korunur, dolaylı yollar açıktır (U-04) |
| BR-PRM-13 | Arayüzde görünen ekran ve işlemler kullanıcının izinlerine göre belirlenir. | Planned |

**R10 ve R11 doğrulaması:** Kurallar `PermissionService.setUserPermissions`, `PermissionService.setRolePermissions` ve `UserServiceImpl.activateUser` içinde uygulanır. `PrivilegeReductionIntegrationTest` (10 test) bu davranışları ve sınırlarını doğrular; kayıtlı son çalıştırmada hepsi geçti.

---

## 3. Giriş ve audit

### 3.1 Authentication

| Kimlik | Kural | Durum |
|---|---|---|
| BR-AUT-01 | **E-posta ile giriş yalnızca sahip içindir.** `portalAddress` gönderilmezse `identifier` her zaman şirket e-postası sayılır ve o şirketin `owner` hesabı aranır. | Implemented |
| BR-AUT-02 | **Giriş adresi ve kullanıcı adıyla giriş herkese açıktır.** `portalAddress` gönderilirse `identifier` her zaman o şirketteki kullanıcı adı sayılır. Personelin tek giriş yolu budur; sahip de `owner` kullanıcı adıyla kullanabilir. | Implemented |
| BR-AUT-03 | Kullanıcı adı ve e-postada harf büyüklüğü fark etmez. | Implemented |
| BR-AUT-04 | Yanlış parola, bulunmayan hesap, pasif hesap ve pasif şirket aynı hata cevabını alır. | Implemented |
| BR-AUT-05 | Giriş süreli bir JWT üretir. Süre ayarlanabilir; varsayılan 15 dakikadır. Yenileme yoktur, süre dolunca yeniden giriş gerekir. | Implemented |
| BR-AUT-06 | Token kullanıcıyı ve şirketi tanıtır. İçindeki rol adı yetki vermez; izinler her istekte veritabanından okunur. | Implemented |
| BR-AUT-07 | Kullanıcı bulunmuyorsa, kullanıcı veya şirket pasifse ya da token sürümü eskiyse istek reddedilir. Pasif şirketi açma istisnası BR-COM-10'dadır. | Implemented |
| BR-AUT-08 | Token süresi dolana kadar aynı hesap birden fazla cihazda açık kalabilir. | Implemented: oturum sayısı sınırlanmaz |
| BR-AUT-09 | Her aktif kullanıcı, mevcut parolasını girerek kendi parolasını değiştirebilir. Ayrı izin gerekmez. | Implemented |
| BR-AUT-10 | Parola değişince kullanıcının `tokenVersion` değeri artar ve önceki bütün token'ları geçersiz olur. Değişikliği yöneticinin yapması sonucu değiştirmez. | Implemented |
| BR-AUT-11 | Kendi parolasını değiştiren kullanıcı yeniden giriş yapar. | Implemented |
| BR-AUT-12 | Başarısız deneme sınırları varsayılan olarak: aynı IP ve hesap 5 dakikada 5, aynı IP 5 dakikada 30, aynı hesap 15 dakikada 30. Sahibin iki giriş yolu aynı hesap sayacını kullanır. | Implemented; değerler ayarlanabilir |
| BR-AUT-13 | Sınır aşılınca bekleme süresi bildirilir. Bekleme sırasındaki denemeler süreyi uzatmaz; kalıcı kilit yoktur. | Implemented |
| BR-AUT-14 | Kendi parolasını değiştirirken yanlış girilen mevcut parola da aynı sınırlara sayılır. | Implemented |
| BR-AUT-15 | Personel parolasını unutursa, `USER_UPDATE` iznine ve personelin bütün etkin izinlerine sahip başka bir kullanıcı yeni parola belirler (BR-USR-13). | Implemented |
| BR-AUT-16 | Sahibin unuttuğu parolayı sıfırlama süreci. Yönetici sahibin parolasını değiştiremez. | Karar Bekliyor: bugün API'de yolu yok |
| BR-AUT-17 | Çıkış, tek oturumu kapatma ve oturum yenileme kuralları. | Karar Bekliyor |

### 3.2 Audit

| Kimlik | Kural | Durum |
|---|---|---|
| BR-AUD-01 | Şirket bilgisi ve durum değişiklikleri kaydedilir. | Implemented |
| BR-AUD-02 | Kullanıcı oluşturma, ad, parola, rol, durum ve kişisel izin değişiklikleri kaydedilir. | Implemented |
| BR-AUD-03 | Rol oluşturma, adlandırma, silme ve izin değişiklikleri kaydedilir. | Implemented |
| BR-AUD-04 | Kayıt; işlemi yapanı, şirketi, işlemi, ilgili kaydı, zamanı ve IP adresini içerir. Şirket kaydında işlemi yapan boştur. | Implemented: IP adresinin yazıldığına dair test yok |
| BR-AUD-05 | Audit kaydı işlemle aynı transaction'dadır: kayıt yazılamazsa işlem, işlem geri alınırsa kayıt da geri alınır. | Implemented |
| BR-AUD-06 | Kayıtlar değiştirilemez ve silinemez; veritabanı satır güncelleme ve silmeyi reddeder. | Implemented: `TRUNCATE` ve tablo sahibinin müdahalesi engellenmez |
| BR-AUD-07 | Parola, token, e-posta, telefon ve kullanıcı adı değerleri yazılmaz. Rol adları ve IP adresi yazılır. | Implemented |
| BR-AUD-08 | Kayıtları yalnızca `AUDIT_READ` iznine sahip kullanıcı, kendi şirketi için görebilir. | Implemented |
| BR-AUD-09 | Girişler, engellenen denemeler ve yetkisiz istekler bugün kaydedilmez. Bunların kaydedilip kaydedilmeyeceği. | Karar Bekliyor |
| BR-AUD-10 | Sipariş düzenleme, iptal, teslim, ödeme ve stok hareketleri kayıt altına alınır. | Planned: hangilerinin audit'e yazılacağı Karar Bekliyor |
| BR-AUD-11 | Saklama süresi ve kişisel veri silme taleplerinin değiştirilemez kayıtlara etkisi. | Karar Bekliyor |

Okuma işlemleri, başarısız işlemler ve sonucu değiştirmeyen istekler kaydedilmez. Şirket oluşturmanın ayrı olayı yoktur; rol ve sahip oluşturma kayıtlarından anlaşılır.

---

## 4. Planlanan POS modülleri

Bu bölümdeki kuralların **hiçbiri kodda yoktur**. `Planned` kurallar önceki taslaktan gelir ve geliştirmeden önce onaylanmalıdır.

### 4.1 Ürün, kategori ve menü

| Kimlik | Kural | Durum |
|---|---|---|
| BR-PRO-01 | Ürünün adı, fiyatı ve kategorisi vardır. | Planned |
| BR-PRO-02 | Pasif ürün yeni siparişe eklenemez. | Planned |
| BR-PRO-03 | Ürünler kategorilere ayrılır. | Planned |
| BR-PRO-04 | Pasif kategorideki ürünlerden yeni sipariş oluşturulamaz. | Planned |
| BR-PRO-05 | Fiyatı yalnızca yetkili kullanıcı değiştirir. | Planned |
| BR-PRO-06 | Sipariş anındaki fiyat korunur; sonraki değişiklik geçmiş siparişi etkilemez. | Planned |
| BR-PRO-07 | Ürün seçenekleri ve seçenek fiyatları. | Karar Bekliyor |
| BR-PRO-08 | Vergi, indirim, ikram, servis ücreti ve yuvarlama. | Karar Bekliyor |
| BR-PRO-09 | Açık siparişte kullanılan ürün veya kategori pasifleştirilince ne olacağı. | Karar Bekliyor |
| BR-MNU-01 | Menüde yalnızca satışa uygun ürünler bulunur. | Karar Bekliyor: "satışa uygun" tanımı ve menünün ayrı kayıt olup olmadığı açık |
| BR-MNU-02 | Birden fazla, saatli veya müşteriye açık menü kuralları. | Karar Bekliyor |

### 4.2 Masa

| Kimlik | Kural | Durum |
|---|---|---|
| BR-TBL-01 | Her masanın benzersiz bir tanımlayıcısı vardır. | Planned |
| BR-TBL-02 | Masalar işletmenin yerleşimine göre gruplandırılır; bilgilerini yetkili kullanıcı değiştirir. | Planned |
| BR-TBL-03 | Açık adisyonu olan masa doludur. | Planned |
| BR-TBL-04 | Adisyon kapanınca masa yeniden uygun olur. | Karar Bekliyor: çoklu adisyona bağlı, bkz. C-01 |
| BR-TBL-05 | Açık adisyonu olan masa silinemez. | Planned: silme veya pasifleştirme seçimi Karar Bekliyor, bkz. C-02 |
| BR-TBL-06 | Adisyonu başka masaya aktarma ve masa birleştirme. | Karar Bekliyor |

### 4.3 Adisyon

| Kimlik | Kural | Durum |
|---|---|---|
| BR-BIL-01 | Adisyon tek bir işletmeye aittir ve benzersiz bir numarası vardır. | Planned: numaralama biçimi Karar Bekliyor |
| BR-BIL-02 | Adisyon açık veya kapalıdır. Yalnızca açık adisyona sipariş eklenir. | Planned |
| BR-BIL-03 | Bir masada aynı anda kaç açık adisyon olabileceği. | Karar Bekliyor |
| BR-BIL-04 | Toplam, adisyondaki siparişlere göre hesaplanır. | Planned: indirim ve iptalin etkisi Karar Bekliyor |
| BR-BIL-05 | Adisyonu yetkili kullanıcı kapatır; işlem geçmişi korunur. | Planned |
| BR-BIL-06 | Ödenen tutar toplamı karşılamadan adisyon kapanamaz. | Planned: diğer kapatma koşulları Karar Bekliyor |
| BR-BIL-07 | Kapalı adisyonu yeniden açma ve adisyonu bölme. | Karar Bekliyor |
| BR-BIL-08 | Masaya bağlı olmayan adisyon. | Karar Bekliyor |

### 4.4 Sipariş

| Kimlik | Kural | Durum |
|---|---|---|
| BR-ORD-01 | Sipariş açık bir adisyona eklenir ve en az bir ürün içerir. | Planned |
| BR-ORD-02 | Ürüne not eklenebilir. | Planned |
| BR-ORD-03 | Sipariş durumu tanımlı bir akışa göre değişir. | Planned: durum listesi ve geçişler Karar Bekliyor |
| BR-ORD-04 | Ürün ve miktar değişikliği yetki gerektirir ve kaydedilir. | Planned |
| BR-ORD-05 | Hazırlanmaya başlanan veya hazır olan kalemin değiştirilmesi. | Karar Bekliyor |

### 4.5 Mutfak ve bar

| Kimlik | Kural | Durum |
|---|---|---|
| BR-KIT-01 | İşletme birden fazla hazırlık istasyonu tanımlayabilir. | Planned |
| BR-KIT-02 | Sipariş kalemleri ilgili istasyona yönlendirilir. | Planned: istasyonun ürüne mi kategoriye mi bağlanacağı Karar Bekliyor, bkz. C-03 |
| BR-KIT-03 | Hazırlık personeli kendisine yönlendirilen siparişleri görür ve durumunu değiştirir. | Planned |
| BR-KIT-04 | Hazır durumu gerektiğinde geri alınabilir. | Planned: kimin ve ne zamana kadar yapabileceği Karar Bekliyor |
| BR-KIT-05 | Teslim edilen sipariş hazırlık sürecine dönmez; teslim kaydedilir. | Planned |
| BR-KIT-06 | Hazır ürün bildiriminin kime ve nasıl yapılacağı. | Karar Bekliyor |

### 4.6 Ödeme

| Kimlik | Kural | Durum |
|---|---|---|
| BR-PAY-01 | Ödeme açık adisyon üzerinden alınır ve yöntemi kaydedilir. | Planned |
| BR-PAY-02 | Desteklenecek ödeme yöntemleri. | Karar Bekliyor |
| BR-PAY-03 | Bir adisyona birden fazla ödeme yapılabilir. | Planned |
| BR-PAY-04 | Fazla ödeme, para üstü ve bahşiş. | Karar Bekliyor |
| BR-PAY-05 | Ödeme geçmişi korunur. | Planned |
| BR-PAY-06 | Kasa açma, kapama ve sayım farkı. | Karar Bekliyor |

### 4.7 İptal ve iade

| Kimlik | Kural | Durum |
|---|---|---|
| BR-CAN-01 | Sipariş veya kalem iptal edilebilir; iptal geçmişi korunur. | Planned |
| BR-CAN-02 | İptal yetkisini işletme belirler. | Planned |
| BR-CAN-03 | İptalde gerekçe alınır. | Karar Bekliyor: zorunlu olup olmadığı açık |
| BR-CAN-04 | Ödeme iptali ve iade yetki gerektirir. | Planned |
| BR-CAN-05 | İadenin adisyon ve muhasebeye etkisi; kısmi iade. | Karar Bekliyor |
| BR-CAN-06 | İptal ve iadenin stoğa etkisi. | Karar Bekliyor |

### 4.8 Stok ve reçete

| Kimlik | Kural | Durum |
|---|---|---|
| BR-STK-01 | İşletme stok takibini açabilir veya kapatabilir. | Planned: açıp kapatmanın mevcut stoğa etkisi Karar Bekliyor |
| BR-STK-02 | Stok kalemleri tanımlanır ve miktarları izlenir. | Planned |
| BR-STK-03 | Her stok hareketi kaydedilir. | Planned |
| BR-STK-04 | Reçete bir veya daha fazla stok kalemi içerir. Değişikliği geçmiş hareketleri etkilemez. | Planned |
| BR-STK-05 | Stok düşümünün zamanı. Taslak hedef adisyon kapanışıdır. | Karar Bekliyor |
| BR-STK-06 | Stok yetersizse satışın engellenip engellenmeyeceği. | Karar Bekliyor |
| BR-STK-07 | Sayım, fire ve elle düzeltme; birim dönüşümü. | Karar Bekliyor |

### 4.9 Müşteri ve vardiya

| Kimlik | Kural | Durum |
|---|---|---|
| BR-CUS-01 | İşletme müşteri kaydı oluşturabilir ve geçmişini izleyebilir. | Planned: tutulacak veriler Karar Bekliyor |
| BR-CUS-02 | Sadakat puanı, ödül ve kampanyalar. | Karar Bekliyor |
| BR-SHF-01 | Personelin vardiya başlangıcı ve bitişi kaydedilir. | Planned: işlemi kimin yapacağı Karar Bekliyor |
| BR-SHF-02 | Vardiya raporları ve personel performansı. | Karar Bekliyor |

---

## 5. Platform kuralları

| Kimlik | Kural | Durum |
|---|---|---|
| BR-OFF-01 | İnternet kesilince merkeze aktarılmamış işlemler korunur. | Planned |
| BR-OFF-02 | Elektrik kesintisinden sonra cihaza kaydedilmiş işlemler erişilebilir olur. | Planned |
| BR-OFF-03 | Bağlantı dönünce bekleyen işlemler bir kez aktarılır; çift kayıt oluşmaz. | Planned |
| BR-OFF-04 | Kesintide izin verilecek işlemler; ödeme ve adisyon kapatmanın durumu. | Karar Bekliyor |
| BR-OFF-05 | Çakışan değişikliklerin çözümü; kesintide oturum süresi, pasifleştirme ve yetki denetimi. | Karar Bekliyor |
| BR-SUB-01 | Deneme ve abonelik bitince erişim ve verinin durumu. | Karar Bekliyor |
| BR-BCK-01 | Yedekleme sıklığı, saklama süresi ve geri yükleme kuralları. | Karar Bekliyor |

---

## 6. Karar bekleyen kurallar

Ürün kapsamı kararları `PRODUCT_REQUIREMENTS.md` Bölüm 12'dedir.

| No | Cevaplanacak soru | Kurallar |
|---|---|---|
| K-01 | Pasif şirket token bitince nasıl açılacak? | BR-COM-11 |
| K-02 | Şirket kaydı ve e-posta nasıl doğrulanacak? | BR-COM-12 |
| K-03 | Sahip unuttuğu parolayı nasıl sıfırlayacak? | BR-AUT-16 |
| K-04 | Çıkış ve oturum yenileme nasıl çalışacak? | BR-AUT-17 |
| K-05 | Uzunluk dışında hangi parola kuralları olacak? | BR-USR-15 |
| K-06 | Sahiplik devredilebilecek mi? | BR-OWN-06 |
| K-07 | Hangi giriş ve POS olayları audit'e yazılacak, ne kadar saklanacak? | BR-AUD-09–11 |
| K-08 | Şube ve çok şirketli kullanıcı sınırları ne olacak? | BR-TEN-05 |
| K-09 | Daha yetkili rolün adını değiştirmek veya boş rolü silmek için de izin karşılaştırması gerekecek mi? | BR-ROL-07 |
| K-10 | Seçenek, vergi, indirim, ikram ve pasif ürün kuralları ne olacak? | BR-PRO-07–09 |
| K-11 | Menü ayrı bir kayıt mı, yoksa aktif ürünlerin listesi mi? | BR-MNU-01, 02 |
| K-12 | Masada kaç açık adisyon olabilir; masa silinir mi, pasifleşir mi; aktarma olacak mı? | BR-TBL-04–06, BR-BIL-03 |
| K-13 | Adisyon nasıl numaralanacak, kapanacak, bölünecek ve yeniden açılacak? Masasız olabilecek mi? | BR-BIL-01, 04, 06–08 |
| K-14 | Sipariş durumları ve değişiklik sınırları neler? | BR-ORD-03, 05 |
| K-15 | İstasyon neye bağlanacak, hazır bildirimi ve geri alma nasıl olacak? | BR-KIT-02, 04, 06 |
| K-16 | Ödeme yöntemleri, fazla ödeme, bahşiş ve kasa kuralları ne olacak? | BR-PAY-02, 04, 06 |
| K-17 | İptal gerekçesi zorunlu mu; iade adisyonu, muhasebeyi ve stoğu nasıl etkileyecek? | BR-CAN-03, 05, 06 |
| K-18 | Stok ne zaman düşecek; yetersizse ne olacak; sayım ve fire nasıl işlenecek? | BR-STK-01, 05–07 |
| K-19 | Müşteri verisi, sadakat ve vardiya kuralları ne olacak? | BR-CUS-01, 02; BR-SHF-01, 02 |
| K-20 | Kesintide neler yapılabilecek, çakışmalar nasıl çözülecek? | BR-OFF-04, 05 |
| K-21 | Abonelik bitince ne olacak; yedekleme kuralları neler? | BR-SUB-01, BR-BCK-01 |
| K-22 | Kendi izin yönetimi yetkisini dolaylı kaybetme yolları kapatılacak mı, yoksa kural daraltılacak mı? | BR-PRM-12 (U-04) |

---

## 7. Çelişkiler, uyuşmazlıklar ve açık riskler

### 7.1 Planlanan kurallar arasındaki çelişkiler

| No | Çelişki | Durum |
|---|---|---|
| C-01 | Önceki taslak, adisyon kapanınca masanın uygun olacağını söylüyordu; masadaki açık adisyon sayısı ise açıktı. Birden fazla adisyon olabilirse biri kapanınca masa hâlâ dolu olmalıdır. | Karar Bekliyor (K-12) |
| C-02 | İş kuralları masayı "silmekten", ürün gereksinimleri "pasifleştirmekten" söz ediyordu. | Karar Bekliyor (K-12) |
| C-03 | Taslak kural ürünü istasyona yönlendiriyor; `DB_SCHEMA.md` istasyonu kategoriye bağlıyor. | Karar Bekliyor (K-15) |

### 7.2 Kod ile doküman arasındaki uyuşmazlıklar ve açık riskler

Aşağıdaki maddelerin hepsi **açıktır**; hiçbiri çözülmemiştir.

| No | Tür | Konu | Dayanak |
|---|---|---|---|
| U-01 | Eksik özellik | Personelin adı ve soyadı kaydedilmiyor (BR-USR-07). | `users` tablosu ve kullanıcı DTO'ları |
| U-02 | Eksik özellik | İlk girişte parola değiştirme istenmiyor (BR-USR-14). | `AuthenticationService.login` |
| U-03 | **Açık risk** | En az uzunluk, boşluklar silinmeden önce denetleniyor. Boşluk eklenmiş tek harfli şirket, kullanıcı veya rol adı doğrulamayı geçiyor, sonra tek harf olarak kaydediliyor (BR-COM-03, BR-USR-04, BR-ROL-02). | İstek doğrulaması ayrıca çalıştırılarak görüldü; kayıt adımı kod incelemesine dayanır. Projede testi yok |
| U-04 | **Açık risk** | Kişi kendi izin yönetimi yetkisini dolaylı yollarla kaybedebilir (BR-PRM-12). Yollar aşağıdadır. | Kod incelemesi; testi yok |
| U-05 | **Açık risk** | Kullanıcıya başka şirketin rolü atanırsa 400, var olmayan rol atanırsa 404 döner. İkisi de reddedilir, ancak fark rolün varlığını belli eder (BR-TEN-02). | `UserServiceImpl.findRoleOfCompany`, `UserControllerIntegrationTest` |

**U-04'ün yolları:** Kod, yalnızca kullanılan işlemin dayandığı izni korur.

1. Rol izinlerini değiştirirken `ROLE_PERMISSION_MANAGE` korunur. Kişi, kendi rolünden `USER_PERMISSION_MANAGE` iznini kaldırabilir.
2. Kişisel izinleri değiştirirken `USER_PERMISSION_MANAGE` korunur. Kişi, kendisine `ROLE_PERMISSION_MANAGE` için DENY ekleyebilir veya bu iznin GRANT kaydını kaldırabilir.
3. Personel güncellemede bu denetim yoktur. Kişi, `USER_UPDATE` izniyle kendisine izin yönetimi içermeyen bir rol atayabilir.

Kaybedilen izni, o izne sahip başka bir yetkili geri verebilir. Sahibin yetkisi korunduğu için şirket yönetimsiz kalmaz. Yolların kapatılıp kapatılmayacağı K-22'de karar bekliyor.

### 7.3 `DB_SCHEMA.md` planındaki eksikler

Bu tablolar henüz oluşturulmadı. Geliştirmeden önce plan şu kurallarla uyumlu hâle getirilmelidir:

- `tables`: masa adı veya numarası, grup ve durum yok (BR-TBL-01, 02).
- `categories`: aktiflik alanı yok (BR-PRO-04).
- `bills`: adisyon numarası yok (BR-BIL-01).
- `order_items`: not ve iptal gerekçesi yok (BR-ORD-02, BR-CAN-03).
- `payments`: iptal ve iade bilgisi yok (BR-CAN-04).
- Stok takibini şirket düzeyinde açıp kapatan alan yok (BR-STK-01).
- `stock_movements`, `recipes` ve `recipe_items`: `company_id` yok (BR-TEN-04).
- Menü, müşteri, vardiya ve abonelik tabloları yok.

---

## 8. Geçmiş kararlar ve eski numaralar

### 8.1 Geçerliliğini yitiren kurallar

| Eski kural | Yerine geçen |
|---|---|
| Şirket e-postası giriş bilgisi değildir ve benzersiz olması gerekmez. | BR-COM-04 |
| Kayıt akışı tanımlanana kadar şirket oluşturma herkese açık sunulmaz. | BR-COM-01, 02 |
| Pasif şirketin erişimi ve yeniden açılması belirlenmemiştir. | BR-COM-09, 10; kalan kısım BR-COM-11 |
| Bütün kullanıcılar giriş adresi ve kullanıcı adıyla girer. | BR-AUT-01, 02: sahip e-postayla da girebilir |
| Yönetici, personelin yetkilerini sınırsızca değiştirebilir. | BR-USR-13, BR-PRM-08–10 |
| Yönetici, her personelin parolasını sıfırlayabilir. | BR-AUT-15 |
| Personel hesabı silinebilir. | BR-USR-10: yalnızca pasifleştirilir |

### 8.2 Eski numaraların karşılıkları

Diğer raporlar 0.1 sürümündeki numaralara atıf yapabilir.

| 0.1 sürümü | 0.2 sürümü |
|---|---|
| 1.1 | BR-COM, BR-TEN |
| 1.2/1, 3, 4, 12 | BR-USR-01, 02 |
| **1.2/2 (ad ve soyad)** | **BR-USR-07** |
| 1.2/5, 6 | BR-USR-13, BR-PRM-08–10 |
| 1.2/7–9 | BR-USR-10, 11 |
| **1.2/10 (ilk girişte parola)** | **BR-USR-14** |
| 1.2/11 | BR-AUT-15 |
| 1.3/1–8 | BR-ROL-01, BR-PRM-02, 03, 06 |
| 1.3/9, 10 | BR-AUT-01, 02 |
| 1.3/11 | BR-PRM-13 |
| 1.3/12 | BR-PRM-07 |
| 1.3/13, 14 | BR-ROL-03, BR-PRM-08 |
| 1.3/15 | BR-USR-12, BR-PRM-12 |
| 1.3/16 | BR-OWN-01–04 |
| 1.3/17 | BR-AUT-09 |
| 1.3/18 (R10, R11) | BR-USR-13, BR-PRM-09, 10 |
| 1.3/19 | BR-COM-06 |
| 2–3 | BR-TBL, BR-BIL |
| 4–5 | BR-ORD, BR-CAN, BR-KIT |
| 6 | BR-PAY, BR-CAN |
| 7 | BR-PRO |
| 8 | BR-STK, BR-CAN-06 |
| 9–10 | BR-CUS, BR-SHF |
| 11 | BR-OFF, BR-TEN, BR-AUD, BR-BCK |
