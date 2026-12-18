# Masera POS – Ürün Gereksinimleri

**Doküman sürümü:** 0.2
**Son güncelleme:** 18 Aralık 2026
**Durum:** Taslak
**Hedef pazar:** Türkiye
**İş modeli:** SaaS (abonelik)

Bu doküman **ürünün hangi özelliklere sahip olması gerektiğini** anlatır. Özelliklerin hangi kurallara göre çalışacağı [BUSINESS_RULES.md](BUSINESS_RULES.md) içindedir; ilgili kurallara `BR-...` kimlikleriyle atıf yapılır.

### Durum etiketleri

| Etiket | Anlamı |
|---|---|
| **Implemented** | Tanımlanan davranışın tamamı kodda var ve otomatik testle doğrulanmış. Testi olmayan bir ayrıntı varsa satırda yazılır |
| **Partially Implemented** | Davranışın bir kısmı kodda var; eksik kısmı satırda yazılır |
| **Planned** | Ürün kapsamında, ancak kodda yok. Ayrıntılarının bir kısmı açık olabilir |
| **Not Decided** (`Karar Bekliyor`) | Kapsamı, yöntemi veya kuralı henüz kararlaştırılmamış. İki ifade aynı anlamdadır |

Etiketler iki dokümanda aynı anlamdadır. Bu doküman `Not Decided`, `BUSINESS_RULES.md` ise `Karar Bekliyor` ifadesini kullanır.

- Uygulanmış bir gereksinim, bağlı olduğu kurallardan biri eksikse `Partially Implemented` sayılır.
- `Planned` bir gereksinimin bazı kuralları `Karar Bekliyor` olabilir: özellik kapsamdadır, kuralı henüz belirlenmemiştir.

Durumlar yalnızca backend'i gösterir. **Arayüz henüz yoktur**; uygulanan özellikler bugün yalnızca API üzerinden kullanılabilir.

### İçindekiler

1. Ürün tanımı
2. İş modeli
3. Pazar ve rekabet
4. Kapsam ve MVP
5. Kullanıcı türleri
6. Uygulanan temel modüller
7. Planlanan POS modülleri
8. Platform gereksinimleri
9. Fonksiyonel olmayan gereksinimler
10. Teknik kararlar
11. Test, pilot ve yayına alma
12. Karar bekleyen ürün konuları
13. Uygulanan gereksinimlerin kod ve test karşılıkları

---

## 1. Ürün tanımı

### 1.1 Amaç

Masera POS, kafe ve restoranların günlük operasyonlarını tek yerden yönetmesini sağlayan bir işletme yönetim yazılımıdır. Hedefleri:

- Masa, adisyon, sipariş, ödeme ve stok süreçlerini tek platformda toplamak
- Elle yapılan işleri ve bunlardan doğan hataları azaltmak
- Çalışanları görevlerine göre yetkilendirmek
- Siparişlerin hazırlık birimlerine zamanında ulaşmasını sağlamak
- İşletme sahibine operasyonu merkezi olarak izletmek
- İnternet ve elektrik kesintilerinde veri kaybını önlemek

### 1.2 Vizyon

Operasyonun bütün adımlarını birleştiren, sade ve sürdürülebilir bir platform olmak; uzun vadede farklı işletme türlerine uyarlanabilmek.

### 1.3 Hedef müşteri

1. İlk aşama: küçük ve orta ölçekli kafeler
2. Sonraki aşama: operasyonunu dijital ortamda yönetmek isteyen restoranlar

### 1.4 Değer önerisi

- Küçük işletmenin bütçesine uygun abonelik
- Kolay öğrenilen, sade kullanım
- Telefon, tablet ve bilgisayardan erişim
- Özel donanım zorunluluğu olmaması
- Kesintilerde veri güvenliğine öncelik verilmesi

---

## 2. İş modeli

| Konu | Mevcut karar | Durum |
|---|---|---|
| Gelir | Aylık veya yıllık abonelik | Planned |
| Fiyat | İlk hedef yaklaşık 1.000 TL/ay; nihai fiyat araştırma ve maliyetlere göre belirlenecek | Not Decided |
| Paketler | Sayı, kapsam ve fiyat belirlenmedi | Not Decided |
| Deneme | 15 gün ücretsiz | Planned |
| Kampanya | Deneme sonunda 12 aylık sözleşme yapana 1 ay ücretsiz | Planned |
| Müşteri kazanımı | Önce bir pilot kafe, sonra referanslarla büyüme | Planned |

Abonelik gereksinimleri Bölüm 8.2'dedir.

---

## 3. Pazar ve rekabet

Rakip analizi henüz yapılmadı. Rakipler şu ölçütlerle değerlendirilecek: abonelik fiyatı, kullanıcı deneyimi, masa ve adisyon, sipariş ve mutfak, stok, personel ve yetki, kesintide çalışma, destek ve deneme seçenekleri.

Aşağıdaki SWOT başlıkları **doğrulanmamış varsayımlardır**:

| Alan | Değerlendirilecek konular |
|---|---|
| Güçlü yönler | Rekabetçi fiyat, kolay kullanım, merkezi yönetim, kesintiye hazırlık, düşük donanım ihtiyacı |
| Zayıf yönler | Yeni marka, az referans, sınırlı kaynak, destek süreçlerinin kurulması gereği |
| Fırsatlar | Küçük işletmelerin dijitalleşmesi, bulut ve mobil kullanımın artması, mevcut ürünlerin deneyim eksikleri |
| Tehditler | Yerleşik rakipler, fiyat rekabeti, sistem değiştirme isteksizliği, veri güvenliği ve kesinti riskleri |

---

## 4. Kapsam ve MVP

| Alan | Durum |
|---|---|
| Şirket yönetimi | Partially Implemented |
| Personel yönetimi | Partially Implemented |
| Rol ve izin yönetimi | Partially Implemented |
| Giriş ve oturum | Partially Implemented |
| İşlem kaydı (audit) | Partially Implemented |
| Ürün, kategori, menü | Planned |
| Masa, adisyon, sipariş | Planned |
| Mutfak ve bar | Planned |
| Ödeme | Planned |
| Stok ve reçete | Planned |
| Müşteri yönetimi ve raporlama | Planned |
| Kullanıcı arayüzü | Planned |

Eksik kalan kısımlar Bölüm 6'daki satırlarda yazılıdır.

**MVP kapsamı kesinleşmedi.** Bilinen hedef, ilk sürümün temel adisyon ve sipariş işlerini yapabilmesidir.

MVP sonrasında değerlendirilecekler: gelişmiş raporlama, sadakat, gelişmiş stok ve reçete, vardiya, gelişmiş müşteri analizi, çoklu şube. Temel ve gelişmiş stok arasındaki sınır tanımlı değildir (PD-01).

---

## 5. Kullanıcı türleri

| Tür | Açıklama | Durum |
|---|---|---|
| İşletme sahibi (`OWNER`) | Şirket kaydında oluşur; şirketin tek sahibidir ve bütün izinlere sahiptir | Implemented |
| Personel | Şirketin tanımladığı tek bir role bağlı kullanıcı | Implemented |
| Platform yöneticisi | Bütün müşterileri yöneten Masera çalışanı | Not Decided |

Yönetici, garson, kasiyer, mutfak ve bar personeli **sabit kullanıcı türleri değildir**. İşletme bu görevleri kendi rolleri olarak tanımlar. Hazır rol şablonu sunulup sunulmayacağı kararlaştırılmadı (PD-02).

---

## 6. Uygulanan temel modüller

Kod ve test karşılıkları Bölüm 13'tedir.

### 6.1 Şirket ve tenant yönetimi

Her işletme bir tenant'tır: verisi diğer işletmelerden ayrı tutulur.

| Kimlik | Gereksinim | Durum | Kurallar |
|---|---|---|---|
| FR-001 | İşletme, giriş yapmadan kaydolabilmeli; sahip hesabı kayıtla birlikte oluşmalı | Partially Implemented: ad uzunluğu denetimi aşılabiliyor (U-03) | BR-COM-01–05 |
| FR-002 | Yetkili kullanıcı işletme bilgilerini görebilmeli ve değiştirebilmeli | Partially Implemented: ad uzunluğu denetimi aşılabiliyor (U-03) | BR-COM-03–07 |
| FR-003 | İşletme, verisi silinmeden pasifleştirilebilmeli ve yeniden açılabilmeli | Partially Implemented: oturum süresi dolduktan sonra açma yolu yok | BR-COM-08–11 |
| FR-004 | Her işletme yalnızca kendi şirket, personel, rol, izin ve audit verisine erişebilmeli | Implemented: yalnızca mevcut modüller; POS verileri için Bölüm 7 | BR-TEN-01–03 |
| FR-005 | Kayıt, sahte ve otomatik başvurulara karşı korunmalı; e-posta doğrulanmalı | Planned | BR-COM-12 |

### 6.2 Personel yönetimi

| Kimlik | Gereksinim | Durum | Kurallar |
|---|---|---|---|
| FR-010 | Yetkili kullanıcı; kullanıcı adı, parola ve rolle personel hesabı açabilmeli | Partially Implemented: kullanıcı adı uzunluğu denetimi aşılabiliyor (U-03) | BR-USR-01–06 |
| FR-011 | Personelin adı ve soyadı kaydedilebilmeli | Planned: veritabanında ve API'de alan yok | BR-USR-07 |
| FR-012 | Personel listelenebilmeli, sayfalanabilmeli ve aktifliğe göre süzülebilmeli | Implemented | BR-TEN-02 |
| FR-013 | Personelin kullanıcı adı, rolü ve parolası değiştirilebilmeli | Partially Implemented: kullanıcı adı uzunluğu denetimi aşılabiliyor (U-03) | BR-USR-04, 05, 08, 09 |
| FR-014 | Personel hesabı pasifleştirilebilmeli ve yeniden açılabilmeli | Implemented | BR-USR-10–12 |
| FR-015 | Yönetici, kendisinden daha yetkili bir personelin hesabını güncelleyememeli, pasifleştirememeli ve aktifleştirememeli | Implemented | BR-USR-13 |
| FR-016 | Personel ilk girişte geçici parolasını değiştirmeli | Planned: kodda yok | BR-USR-14 |

### 6.3 Dinamik rol ve izin sistemi

| Kimlik | Gereksinim | Durum | Kurallar |
|---|---|---|---|
| FR-020 | İşletme kendi rollerini oluşturabilmeli, adlandırabilmeli ve silebilmeli | Partially Implemented: rol adı uzunluğu denetimi aşılabiliyor (U-03) | BR-ROL-01–07 |
| FR-021 | İşletme sahibinin hesabı, rolü ve izinleri korunmalı | Implemented | BR-OWN-01–05 |
| FR-030 | Sistem ortak bir izin kataloğu sunmalı | Implemented: 17 izin | BR-PRM-01 |
| FR-031 | İzinler rollere atanabilmeli | Implemented | BR-PRM-02 |
| FR-032 | Tek bir kullanıcıya ek izin veya yasak tanımlanabilmeli | Implemented | BR-PRM-03–05 |
| FR-033 | Her korumalı işlemde kullanıcının güncel izni denetlenmeli | Implemented | BR-PRM-06, 07 |
| FR-034 | Yetki yükseltme, daha yetkili kişinin yetkisini azaltma ve kendi izin yönetimi yetkisini kaldırma engellenmeli | Partially Implemented: ilk ikisi engelleniyor; kişi kendi izin yönetimi yetkisini dolaylı yollarla kaybedebiliyor (U-04) | BR-PRM-08–12 |

### 6.4 Giriş ve oturum

| Kimlik | Gereksinim | Durum | Kurallar |
|---|---|---|---|
| FR-040 | Sahip; şirket e-postasıyla veya giriş adresi (`portalAddress`) ve kullanıcı adıyla, personel ise giriş adresi ve kullanıcı adıyla giriş yapabilmeli | Implemented | BR-AUT-01–04 |
| FR-041 | Girişte süreli bir erişim token'ı (JWT) verilmeli | Implemented | BR-AUT-05–08 |
| FR-042 | Kullanıcı kendi parolasını değiştirebilmeli; eski oturumları kapanmalı | Implemented | BR-AUT-09–11 |
| FR-043 | Parola tahmini denemeleri sınırlandırılmalı | Implemented | BR-AUT-12–14 |
| FR-044 | Yönetici, unutulan personel parolasını sıfırlayabilmeli | Implemented | BR-AUT-15 |
| FR-045 | Sahip, unuttuğu parolayı güvenli bir yolla sıfırlayabilmeli | Planned: API'de yolu yok | BR-AUT-16 |
| FR-046 | Çıkış, açık oturumları görme ve tek oturumu kapatma sunulmalı | Not Decided | BR-AUT-17 |
| FR-047 | Uzun vardiyalarda sık giriş gerektirmeyen bir oturum yöntemi olmalı | Not Decided | BR-AUT-17 |

### 6.5 İşlem kaydı (audit)

| Kimlik | Gereksinim | Durum | Kurallar |
|---|---|---|---|
| FR-050 | Şirket, personel, rol ve izin değişiklikleri kaydedilmeli | Implemented | BR-AUD-01–07 |
| FR-051 | Yetkili kullanıcı kendi işletmesinin kayıtlarını listeleyebilmeli | Implemented | BR-AUD-08 |
| FR-052 | Giriş olayları sonradan incelenebilmeli | Not Decided | BR-AUD-09 |
| FR-053 | Kayıtlar tarih, kullanıcı ve işlem türüne göre süzülebilmeli | Not Decided | – |
| FR-054 | POS modüllerindeki kritik işlemler de kaydedilmeli | Planned | BR-AUD-10 |

### 6.6 Açık riskler

Ayrıntıları `BUSINESS_RULES.md` Bölüm 7.2'dedir. Üçü de kodda **açıktır**.

| No | Risk | Etkilenen gereksinim |
|---|---|---|
| U-03 | Boşluk eklenerek en az uzunluktan kısa şirket, kullanıcı veya rol adı kaydedilebilir | FR-001, FR-002, FR-010, FR-013, FR-020 |
| U-04 | Kişi kendi izin yönetimi yetkisini dolaylı yollarla kaybedebilir | FR-034 |
| U-05 | Başka şirketin rolünü atama denemesinde cevap kodu, rolün varlığını belli eder; atama yine reddedilir | FR-004 |

---

## 7. Planlanan POS modülleri

Bu bölümdeki özelliklerin **hiçbiri kodda yoktur**. Kurallarının açık kalan kısımları [BUSINESS_RULES.md](BUSINESS_RULES.md) içinde `Karar Bekliyor` olarak işaretlidir.

**Tenant izolasyonu:** Masa, ürün, adisyon, sipariş, ödeme ve stok verileri için izolasyon da henüz yoktur, çünkü bu tablolar oluşturulmadı. Her modül BR-TEN-04 kuralını kendi geliştirmesinde sağlamalı ve test etmelidir.

### 7.1 Ürün, kategori ve menü

| Kimlik | Gereksinim | Durum | Kurallar |
|---|---|---|---|
| FR-100 | Ürün; ad, fiyat ve kategoriyle tanımlanabilmeli, pasifleştirilebilmeli | Planned | BR-PRO-01, 02 |
| FR-101 | Kategori oluşturulabilmeli, düzenlenebilmeli ve pasifleştirilebilmeli | Planned | BR-PRO-03, 04 |
| FR-102 | Ürün fiyatı değiştirilebilmeli; geçmiş siparişler etkilenmemeli | Planned | BR-PRO-05, 06 |
| FR-103 | Porsiyon, boy ve ek malzeme gibi ürün seçenekleri | Not Decided | BR-PRO-07 |
| FR-104 | Vergi oranı, indirim, ikram ve servis ücreti | Not Decided | BR-PRO-08 |
| FR-110 | İşletme satışa sunduğu ürünlerden menü oluşturabilmeli | Planned | BR-MNU-01 |
| FR-111 | Birden fazla, saatli veya müşteriye açık (QR) menü | Not Decided | BR-MNU-02 |

### 7.2 Masa, adisyon ve sipariş

| Kimlik | Gereksinim | Durum | Kurallar |
|---|---|---|---|
| FR-120 | Masa oluşturulabilmeli, düzenlenebilmeli ve gruplandırılabilmeli | Planned | BR-TBL-01, 02 |
| FR-121 | Masaların boş veya dolu durumu görülebilmeli | Planned | BR-TBL-03, 04 |
| FR-122 | Adisyon başka masaya taşınabilmeli | Not Decided | BR-TBL-06 |
| FR-130 | Masaya adisyon açılabilmeli; açık adisyonlar görülebilmeli | Planned | BR-BIL-01–03 |
| FR-131 | Adisyon toplamı ve ödeme durumu izlenebilmeli | Planned | BR-BIL-04 |
| FR-132 | Yetkili kullanıcı adisyonu kapatabilmeli | Planned | BR-BIL-05, 06 |
| FR-133 | Masasız satış: paket servis, gel-al veya hızlı satış | Not Decided | BR-BIL-08 |
| FR-140 | Açık adisyona not içerebilen sipariş eklenebilmeli | Planned | BR-ORD-01, 02 |
| FR-141 | Sipariş kalemleri ve miktarları değiştirilebilmeli | Planned | BR-ORD-04 |
| FR-142 | Siparişin durumu izlenebilmeli | Planned | BR-ORD-03 |
| FR-143 | Sipariş veya kalem, yetkiye bağlı olarak iptal edilebilmeli | Planned | BR-CAN-01–03 |

### 7.3 Mutfak ve bar

| Kimlik | Gereksinim | Durum | Kurallar |
|---|---|---|---|
| FR-150 | Mutfak ve bar gibi hazırlık istasyonları tanımlanabilmeli | Planned | BR-KIT-01 |
| FR-151 | Sipariş kalemleri ilgili istasyona iletilmeli | Planned | BR-KIT-02 |
| FR-152 | Hazırlık personeli siparişleri görüp durumlarını değiştirebilmeli | Planned | BR-KIT-03–05 |
| FR-153 | Hazır ürün ilgili personele bildirilmeli | Planned: bildirim yöntemi kararlaştırılmadı | BR-KIT-06 |
| FR-154 | Mutfak veya müşteri fişi yazdırma | Not Decided | – |

### 7.4 Ödeme

| Kimlik | Gereksinim | Durum | Kurallar |
|---|---|---|---|
| FR-160 | Açık adisyondan farklı yöntemlerle ödeme alınabilmeli | Planned | BR-PAY-01, 02 |
| FR-161 | Parçalı ödeme yapılabilmeli | Planned | BR-PAY-03 |
| FR-162 | Ödeme geçmişi görülebilmeli | Planned | BR-PAY-05 |
| FR-163 | Yetkili kullanıcı ödeme iptali ve iade yapabilmeli | Planned | BR-CAN-04–06 |
| FR-164 | Banka POS cihazı veya ödeme kuruluşu entegrasyonu | Not Decided | – |
| FR-165 | Yazar kasa ve e-belge gibi mali yükümlülüklere uyum | Not Decided: uzman görüşü gerekli | – |
| FR-166 | Kasa açılışı, kapanışı ve gün sonu sayımı | Not Decided | BR-PAY-06 |

### 7.5 Stok, envanter ve reçete

| Kimlik | Gereksinim | Durum | Kurallar |
|---|---|---|---|
| FR-170 | İşletme stok takibini açabilmeli veya kapatabilmeli | Planned | BR-STK-01 |
| FR-171 | Stok kalemleri ve miktarları izlenebilmeli | Planned | BR-STK-02 |
| FR-172 | Stok hareketleri kaydedilmeli | Planned | BR-STK-03 |
| FR-173 | Sayım, fire, düşük stok uyarısı ve tedarikçi takibi | Not Decided | BR-STK-07 |
| FR-180 | Ürüne, stok kalemlerinden oluşan reçete tanımlanabilmeli | Planned | BR-STK-04 |
| FR-181 | Satışın stok tüketimi hesaplanabilmeli | Planned | BR-STK-05, 06 |

### 7.6 Müşteri, vardiya ve raporlama

| Kimlik | Gereksinim | Durum | Kurallar |
|---|---|---|---|
| FR-190 | Müşteri kaydı tutulabilmeli ve geçmişi görülebilmeli | Planned | BR-CUS-01 |
| FR-191 | Puan, ödül veya kampanya temelli sadakat sistemi | Not Decided | BR-CUS-02 |
| FR-200 | Vardiya başlangıcı ve bitişi kaydedilebilmeli | Planned: MVP sonrası | BR-SHF-01 |
| FR-210 | Günlük, ürün bazlı ve ödeme yöntemine göre satış raporları | Planned: ayrıntılar açık | – |
| FR-211 | Personel işlem ve stok raporları | Planned: ayrıntılar açık | – |
| FR-212 | Vardiya bazlı rapor ve personel performansı | Not Decided | BR-SHF-02 |

---

## 8. Platform gereksinimleri

### 8.1 Arayüz ve offline çalışma

| Kimlik | Gereksinim | Durum | Kurallar |
|---|---|---|---|
| FR-220 | Telefon, tablet ve bilgisayarda çalışan bir arayüz | Planned: teknoloji Not Decided | BR-PRM-13 |
| FR-230 | İnternet veya elektrik kesintisinde, cihaza kaydedilmiş işlemler korunmalı | Planned: yöntem Not Decided | BR-OFF-01, 02 |
| FR-231 | Bağlantı dönünce bekleyen işlemler, çift kayıt oluşmadan merkeze aktarılmalı | Planned: yöntem Not Decided | BR-OFF-03 |
| FR-232 | Kesinti sırasında yapılabilecek işlemler belirlenmeli | Not Decided | BR-OFF-04, 05 |

### 8.2 Abonelik, platform ve şube

| Kimlik | Gereksinim | Durum | Kurallar |
|---|---|---|---|
| FR-240 | Deneme süresi ve abonelik durumu yönetilebilmeli | Planned | BR-SUB-01 |
| FR-241 | Abonelik bedeli tahsil edilebilmeli | Planned: yöntem Not Decided | BR-SUB-01 |
| FR-242 | Masera ekibi müşterileri yönetip destek verebilmeli | Not Decided | BR-COM-11 |
| FR-250 | Aynı kurulum birden çok bağımsız şirkete hizmet vermeli | Implemented: yalnızca mevcut modüller | BR-TEN-01–03 |
| FR-251 | Bir şirketin birden fazla şubesi yönetilebilmeli | Planned: MVP sonrası, model Not Decided | BR-TEN-05 |
| FR-252 | Aynı kişi tek hesapla birden fazla şirkette çalışabilmeli | Not Decided | BR-TEN-05 |

---

## 9. Fonksiyonel olmayan gereksinimler

### 9.1 Güvenlik ve gizlilik

| Kimlik | Gereksinim | Durum |
|---|---|---|
| NFR-001 | Şirketler arası veri izolasyonu uygulama ve veritabanı katmanında sağlanmalı | Implemented: yalnızca mevcut tablolar (BR-TEN-01–03); audit tablosundaki veritabanı kısıtının ayrı testi yok. POS tabloları Planned (BR-TEN-04) |
| NFR-002 | Parolalar geri çevrilemez biçimde (BCrypt) saklanmalı ve cevaplarda yer almamalı | Implemented |
| NFR-003 | Zayıf veya geçersiz JWT anahtarıyla uygulama açılmamalı | Implemented |
| NFR-004 | Giriş, kayıt ve sağlık kontrolü dışındaki adresler kimlik doğrulaması istemeli | Implemented |
| NFR-005 | Hata cevapları tek biçimde olmalı, iç ayrıntıları göstermemeli | Implemented |
| NFR-006 | Üretimde bağlantılar HTTPS ile korunmalı | Planned |
| NFR-007 | JWT anahtarı, bütün oturumları kapatmadan değiştirilebilmeli | Not Decided |
| NFR-008 | Kişisel veriler için saklama, silme ve aydınlatma kuralları (KVKK) | Not Decided: uzman görüşü gerekli |

### 9.2 Performans ve ölçeklenebilirlik

| Kimlik | Gereksinim | Durum |
|---|---|---|
| NFR-010 | Günlük işlemler yoğun saatlerde gecikmeden yapılabilmeli | Planned: ölçüm yok, sayısal hedef Not Decided |
| NFR-011 | Aynı anda yapılan işlemler veriyi bozmamalı | Partially Implemented: benzersizlik ve parola sürümü korunuyor; aynı alanı değiştiren iki kullanıcıda son yazan kazanır |
| NFR-012 | Listeler sayfalanmalı | Partially Implemented: personel, rol ve audit listeleri sayfalı; izin kataloğu tek liste |
| NFR-013 | Artan işletme ve kullanıcı sayısı desteklenmeli | Planned: giriş sınırı sayaçları bugün tek sunucuya göredir |

### 9.3 Süreklilik ve işletim

| Kimlik | Gereksinim | Durum |
|---|---|---|
| NFR-020 | Veri düzenli yedeklenmeli, geri yükleme denenmeli | Planned |
| NFR-021 | Sağlık durumu izlenebilmeli ve istekler bir kimlikle takip edilebilmeli | Implemented |
| NFR-022 | Merkezi log, izleme ve uyarı sistemi olmalı | Planned |
| NFR-023 | Çalışma süresi hedefi ve kabul edilebilir veri kaybı | Not Decided |
| NFR-024 | Her değişiklikte testler otomatik çalışmalı (CI) | Planned |

### 9.4 Kullanılabilirlik

| Kimlik | Gereksinim | Durum |
|---|---|---|
| NFR-030 | Arayüz farklı ekran boyutlarına uymalı | Planned |
| NFR-031 | Sık yapılan işler az adımla tamamlanmalı, sistem kolay öğrenilmeli | Planned: ölçüt Not Decided |
| NFR-032 | Özel donanım satın alma zorunluluğu olmamalı | Planned |
| NFR-033 | Arayüz dilleri ve erişilebilirlik düzeyi | Not Decided |

---

## 10. Teknik kararlar

| Konu | Karar | Durum |
|---|---|---|
| Backend | Java 21, Spring Boot, Spring Web MVC, Spring Data JPA | Implemented |
| Yardımcılar | MapStruct, Lombok | Implemented |
| Veritabanı | PostgreSQL | Implemented |
| Şema yönetimi | Yalnızca Flyway; Hibernate şemayı değiştirmez (`ddl-auto=none`) | Implemented |
| Kimlik doğrulama | HS256 imzalı JWT; sunucuda oturum tutulmaz | Implemented |
| Mimari | Tek uygulama içinde modüllere ayrılmış yapı | Implemented: modül sınırları otomatik denetlenmiyor |
| Hata biçimi | Bütün endpoint'lerde `CustomErrorResponse` | Implemented |
| Frontend | – | Not Decided |
| Yerel veri saklama ve senkronizasyon | – | Not Decided |
| Barındırma ve dağıtım | – | Not Decided |

**Geçmiş karar:** Hata cevapları için RFC 9457 `ProblemDetail` biçimi seçilmişti. Mevcut API sözleşmesini korumak için bırakıldı.

Tablolar için [DB_SCHEMA.md](database/DB_SCHEMA.md) dosyasına bakın.

---

## 11. Test, pilot ve yayına alma

- **Test türleri:** Birim, entegrasyon ve yetkilendirme testleri vardır. Arayüz, yük ve kesinti testleri henüz yoktur.
- **Tamamlanma ölçütü:** Bir özellik, iş kurallarını karşıladığında ve ilgili testlerden geçtiğinde tamamlanmış sayılır. Kabul kriterleri geliştirmeden önce yazılır.
- **Pilot:** İlk gerçek kullanım bir pilot kafede yapılacak; sonuçlara göre ürün iyileştirilecek.
- **Yayına alma:** Test ve üretim ortamları, yayınlama ve geri dönüş süreçleri henüz tanımlanmadı.
- **Destek:** Hata takibi, güvenlik güncellemeleri, izleme ve müşteri desteği süreçleri kurulacak.

---

## 12. Karar bekleyen ürün konuları

İş kuralı düzeyindeki açık konular `BUSINESS_RULES.md` Bölüm 6'dadır.

| No | Karar | İlgili gereksinim |
|---|---|---|
| PD-01 | MVP kapsamı; temel ve gelişmiş stok arasındaki sınır | Bölüm 4 |
| PD-02 | Hazır rol şablonları sunulacak mı? | FR-020 |
| PD-03 | Offline çalışmanın kapsamı ve yöntemi | FR-230–232 |
| PD-04 | Arayüz teknolojisi ve uygulama türü | FR-220 |
| PD-05 | Uzun oturum, çıkış ve cihaz yönetimi | FR-046, FR-047 |
| PD-06 | Platform yönetimi ve müşteri desteğinin sınırları | FR-242 |
| PD-07 | Paketler, nihai fiyat ve tahsilat yöntemi | FR-240, FR-241 |
| PD-08 | Şube modeli ve tek hesapla çok şirket | FR-251, FR-252 |
| PD-09 | Masasız satış ilk sürümde olacak mı? | FR-133 |
| PD-10 | Yazıcı, ödeme cihazı ve mali sistem entegrasyonları | FR-154, FR-164, FR-165 |
| PD-11 | Ürün seçenekleri, vergi, indirim, ikram ve servis ücreti | FR-103, FR-104 |
| PD-12 | Menü türleri | FR-111 |
| PD-13 | Kasa ve gün sonu işlemleri | FR-166 |
| PD-14 | Sayım, fire, uyarı ve tedarikçi kapsamı | FR-173 |
| PD-15 | Sadakat sistemi ve raporların ayrıntısı | FR-191, FR-210–212 |
| PD-16 | Giriş olaylarının kaydı ve audit süzgeçleri | FR-052, FR-053 |
| PD-17 | Performans, çalışma süresi ve veri kaybı hedefleri | NFR-010, NFR-023 |
| PD-18 | KVKK, saklama süreleri ve anahtar değişimi | NFR-007, NFR-008 |
| PD-19 | Barındırma ve dağıtım | NFR-006, NFR-020, NFR-022 |
| PD-20 | Arayüz dilleri, erişilebilirlik ve kullanım ölçütleri | NFR-031, NFR-033 |

---

## 13. Uygulanan gereksinimlerin kod ve test karşılıkları

`Partially Implemented` gereksinimlerde (\*) yalnızca uygulanan kısmın karşılığı verilir; eksik kısmı ilgili satırdadır.

Son kayıtlı çalıştırmada (18 Aralık 2026) 456 testin tamamı geçti. Testler bu doküman güncellemesi için yeniden çalıştırılmadı; kaynak kod o çalıştırmadan beri değişmedi.

Sınıflar `backend/src/main/java/com/maserapos`, testler `backend/src/test/java/com/maserapos` altındadır.

| Gereksinim | Kaynak kod | Test |
|---|---|---|
| FR-001\* | `CompanyServiceImpl.createCompany` | `CompanyControllerIntegrationTest`, `AuditFailureRollbackIntegrationTest` |
| FR-002\* | `CompanyServiceImpl.getCompany`, `updateCompany` | `CompanyControllerIntegrationTest`, `CompanyEmailProtectionIntegrationTest` |
| FR-003\* | `CompanyServiceImpl.deleteCompany`, `activateCompany` | `CompanyControllerIntegrationTest`, `PermissionIntegrationTest` |
| FR-004, FR-250, NFR-001 | `CurrentUserService`, şirket koşullu repository sorguları, V3 ve V6–V8 yabancı anahtarları | `CompanyUserRoleRelationshipIntegrationTest`, `PermissionIntegrationTest`, `UserControllerIntegrationTest`, `RoleControllerIntegrationTest` |
| FR-010\* | `UserServiceImpl.createUser` | `UserControllerIntegrationTest`, `ConcurrentUsernameIntegrationTest` |
| FR-012 | `UserServiceImpl.getUser`, `getUsers` | `UserControllerIntegrationTest` |
| FR-013\* | `UserServiceImpl.updateUser` | `UserControllerIntegrationTest`, `UserServiceImplTest` |
| FR-014 | `UserServiceImpl.deleteUser`, `activateUser` | `UserControllerIntegrationTest`, `PermissionIntegrationTest` |
| FR-015 | `PermissionService.requireActorCanManageUser` | `UserManagementBoundaryIntegrationTest`, `PasswordTakeoverProtectionIntegrationTest`, `PrivilegeReductionIntegrationTest` |
| FR-020\* | `RoleServiceImpl` | `RoleControllerIntegrationTest`, `RoleServiceImplTest` |
| FR-021 | `OwnerProtectedException` kullanan `UserServiceImpl`, `RoleServiceImpl` ve `PermissionService` metotları | `OwnerProtectionIntegrationTest` |
| FR-030 | `PermissionCode`, `PermissionService.getCatalog`, V6 | `PermissionIntegrationTest` |
| FR-031 | `PermissionService.setRolePermissions` | `PermissionIntegrationTest` |
| FR-032 | `PermissionService.setUserPermissions` | `PermissionIntegrationTest` |
| FR-033 | `AuthorizationService.has`, `PermissionRepository.decide` | `PermissionIntegrationTest` |
| FR-034\* | `PermissionService.requireActorHolds`, `requireActorCanManageUser`; `PermissionRepository.findEffectiveCodesOfUsersLosing` | `PermissionIntegrationTest`, `PrivilegeReductionIntegrationTest` |
| FR-040 | `AuthenticationService.login` | `AuthenticationIntegrationTest` |
| FR-041 | `JwtService.generateToken`, `JwtConfig` | `AuthenticationIntegrationTest`, `JwtConfigTest` |
| FR-042 | `PasswordChangeService.changeOwnPassword`, `UserRepository.incrementTokenVersion`, V9 | `ChangeOwnPasswordIntegrationTest`, `PasswordChangeTokenInvalidationIntegrationTest` |
| FR-043 | `LoginRateLimiter` | `LoginRateLimiterTest`, `LoginRateLimitIntegrationTest`, `TrustedProxyIntegrationTest`, `ForwardedHeaderIgnoredIntegrationTest` |
| FR-044 | `UserServiceImpl.updateUser` | `PasswordTakeoverProtectionIntegrationTest`, `PasswordChangeTokenInvalidationIntegrationTest` |
| FR-050 | `AuditLogService.record`, V7 | `AuditLogIntegrationTest`, `AuditFailureRollbackIntegrationTest` |
| FR-051 | `AuditLogService.getAuditLogs` | `AuditLogIntegrationTest` |
| NFR-002 | `SecurityConfig.passwordEncoder`, `UserResponse` | `UserControllerIntegrationTest`, `CompanyControllerIntegrationTest` |
| NFR-003 | `JwtConfig.secretKey` | `JwtConfigTest` |
| NFR-004 | `SecurityConfig.securityFilterChain` | `PermissionIntegrationTest`, `InfrastructureIntegrationTest` |
| NFR-005 | `GlobalExceptionHandler`, `SecurityErrorHandler` | `PermissionIntegrationTest`, `UserControllerIntegrationTest` |
| NFR-011\* | V8 benzersiz indeksleri, `User` ve `Company` üzerindeki `DynamicUpdate`, `UserRepository.incrementTokenVersion` | `ConcurrentUsernameIntegrationTest`, `PasswordChangeTokenInvalidationIntegrationTest`, `CompanyEmailProtectionIntegrationTest` |
| NFR-012\* | `UserServiceImpl.getUsers`, `RoleServiceImpl.getRoles`, `AuditLogService.getAuditLogs` | `UserControllerIntegrationTest` |
| NFR-021 | `CorrelationIdFilter`, Actuator `health` | `InfrastructureIntegrationTest` |

**Testlerin sınırı:** Entegrasyon testlerinin çoğu kimliği test aracıyla verir. Gerçek girişten alınan token `AuthenticationIntegrationTest`, `ChangeOwnPasswordIntegrationTest` ve `PasswordChangeTokenInvalidationIntegrationTest` gibi testlerde kullanılır. U-04'teki dolaylı yolların testi yoktur.
