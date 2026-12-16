# Adisyon Sistemi – İş Kuralları Dokümantasyonu

**Doküman Sürümü:** 0.1  
**Durum:** Taslak  
**Ürün Adı:** MaseraPOS

---

# 1. Genel İşletme Kuralları

## 1.1 İşletme Yönetimi

- Her işletme kendi operasyonlarını bağımsız olarak yönetebilmelidir.
- İşletme verileri diğer işletmeler tarafından görüntülenememelidir.
- İşletmeye ait personel, masa, ürün, sipariş ve adisyon kayıtları ilgili işletmeye bağlı olmalıdır.
- İşletme sahibi veya yetkilendirilmiş yöneticiler işletme ayarlarını yönetebilmelidir.
- İşletme kaydı fiziksel olarak silinmez; silme işlemi işletmeyi pasif duruma getirir (soft delete) ve işletmeye ait kayıtlar korunur.
- İşletme e-postası işletmenin iletişim e-postasıdır; kullanıcı giriş bilgisi değildir ve benzersiz olmak zorunda değildir.
- İşletme oluşturma, işletme sahibinin kayıt ve onboarding akışının bir parçasıdır. Bu akış tanımlanana kadar işletme oluşturma ve yönetme işlemleri herkese açık olarak sunulmaz.
- Pasif işletmenin kullanıcılarının sisteme erişimi ve işletmenin yeniden aktifleştirilmesi henüz belirlenmemiştir.

### 1.2 Personel Yönetimi

1. İşletme sahibi veya gerekli yetkiye sahip yönetici, işletmeye yeni personel ekleyebilir.
2. Personel hesabı oluşturulurken personelin adı, soyadı, kullanıcı adı ve şifresi belirlenir.
3. Personelin sisteme erişebilmesi için platform üzerinde ayrıca üyelik oluşturması gerekmez.
4. Personel hesabı oluşturulurken doğrudan ilgili işletmeye bağlanır.
5. Personelin görev tanımı ve sistemde gerçekleştirebileceği işlemler, işletme yöneticisi tarafından belirlenir.
6. İşletme yöneticisi, personelin mevcut yetkilerini sonradan değiştirebilir.
7. İşletme yöneticisi, personel hesabını geçici veya kalıcı olarak pasif duruma getirebilir.
8. Pasif durumdaki personel hesabıyla sisteme giriş yapılamaz.
9. Personel hesabı silinse veya pasif duruma getirilse bile personelin geçmiş işlemlerine ait kayıtlar korunur.
10. İlk girişte personelden kendisine verilen geçici şifreyi değiştirmesi istenir.
11. Personel hesabının şifresi unutulduğunda işletme yöneticisi şifre sıfırlama işlemi gerçekleştirebilir.
12. Personel hesapları yalnızca bağlı oldukları işletme kapsamında kullanılabilir.

### 1.3 Rol ve Yetki Yönetimi

1. İşletme sahibi veya gerekli yetkiye sahip yönetici, işletmedeki personelin rollerini ve yetkilerini yönetebilir.
2. Sistem; işletme sahibi, yönetici, garson, kasiyer, mutfak personeli ve bar personeli gibi farklı görev tanımlarını desteklemelidir.
3. Personel rolleri, işletmenin ihtiyaçlarına göre özelleştirilebilir olmalıdır.
4. İşletme yöneticisi, personellere görevlerine uygun yetkiler atayabilir.
5. Bir personele birden fazla yetki verilebilir.
6. Bir personelin yetkileri, görev tanımından bağımsız olarak işletme yöneticisi tarafından düzenlenebilir.
7. Personel yalnızca kendisine tanımlanmış yetkiler kapsamındaki işlemleri gerçekleştirebilir.
8. Yetkisi bulunmayan işlemler personel tarafından gerçekleştirilemez.
9. İşletmedeki tüm kullanıcılar aynı işletmeye ait giriş adresini kullanır.
10. Kullanıcılar giriş ekranında kendi kullanıcı adı ve şifreleriyle sisteme erişir.
11. Kullanıcının giriş sonrasında erişebileceği ekranlar ve gerçekleştirebileceği işlemler, kendisine tanımlanmış yetkilere göre belirlenir.
12. Bir personelin yetkileri değiştirildiğinde yeni yetkiler sonraki işlemlerinde geçerli olur.

---

# 2. Masa Yönetimi Kuralları

## 2.1 Masa Oluşturma

- İşletmeye yeni masa eklenebilmelidir.
- Masalar benzersiz bir tanımlayıcıya sahip olmalıdır.
- Masalar işletmenin fiziksel düzenine göre gruplandırılabilmelidir.

## 2.2 Masa Durumları

- Masalar uygun veya dolu olarak görüntülenebilmelidir.
- Üzerinde açık adisyon bulunan masa dolu kabul edilmelidir.
- Adisyon kapatıldığında masa yeniden uygun duruma geçmelidir.

## 2.3 Masa İşlemleri

- Yetkili kullanıcılar masa bilgilerini düzenleyebilmelidir.
- Üzerinde açık adisyon bulunan masa silinememelidir.
- Masalar arasında adisyon aktarımı yapılabilmesi değerlendirilecektir.

---

# 3. Adisyon Yönetimi Kuralları

## 3.1 Adisyon Oluşturma

- Bir masa için adisyon oluşturulabilmelidir.
- Her adisyon benzersiz bir numaraya sahip olmalıdır.
- Bir adisyon yalnızca tek bir işletmeye ait olmalıdır.
- Bir masada aynı anda kaç açık adisyon bulunabileceği ayrıca belirlenecektir.

## 3.2 Adisyon Durumları

- Adisyonlar açık ve kapalı durumlarına sahip olmalıdır.
- Açık adisyona yeni sipariş eklenebilmelidir.
- Kapalı adisyona yeni sipariş eklenememelidir.
- Adisyon kapatıldığında işlem geçmişi korunmalıdır.

## 3.3 Adisyon İşlemleri

- Açık adisyonun toplam tutarı içerdiği siparişlere göre hesaplanmalıdır.
- Adisyona ait ödeme bilgileri takip edilebilmelidir.
- Yetkili kullanıcılar adisyonu kapatabilmelidir.
- Adisyon kapatma koşulları ayrıca tanımlanacaktır.

---

# 4. Sipariş Yönetimi Kuralları

## 4.1 Sipariş Oluşturma

- Siparişler açık bir adisyona eklenebilmelidir.
- Her sipariş bir veya daha fazla ürün içerebilmelidir.
- Siparişe ürün notu eklenebilmelidir.
- Siparişler ilgili hazırlık birimine yönlendirilmelidir.

## 4.2 Sipariş Durumları

- Siparişlerin hazırlanma süreci takip edilebilmelidir.
- Sipariş durumları belirlenen iş akışına göre değiştirilmelidir.
- Hazır durumuna getirilen siparişler gerektiğinde geri alınabilmelidir.
- Teslim edilmiş siparişler geçmiş kayıtlarında görüntülenebilmelidir.

## 4.3 Sipariş Düzenleme

- Açık adisyona yeni ürün eklenebilmelidir.
- Siparişe eklenen ürünlerin miktarı değiştirilebilmelidir.
- Sipariş düzenleme yetkisi kullanıcı rollerine göre sınırlandırılabilmelidir.
- Sipariş düzenleme işlemleri kayıt altına alınmalıdır.

## 4.4 Sipariş İptali

- Sipariş veya sipariş kalemleri iptal edilebilmelidir.
- İptal işlemlerinde gerekçe alınması hedeflenmektedir.
- İptal yetkileri işletme tarafından belirlenebilmelidir.
- İptal edilen siparişlerin geçmiş kayıtları korunmalıdır.

---

# 5. Mutfak ve Hazırlık Yönetimi Kuralları

## 5.1 Hazırlık İstasyonları

- İşletme birden fazla hazırlık istasyonu tanımlayabilmelidir.
- Hazırlık istasyonları mutfak, bar veya benzeri birimleri temsil edebilmelidir.
- Ürünler tanımlanan hazırlık istasyonlarına yönlendirilmelidir.

## 5.2 Sipariş Hazırlama

- Hazırlık personeli kendisine yönlendirilen siparişleri görüntüleyebilmelidir.
- Hazırlık durumları güncellenebilmelidir.
- Hazır olan ürünler ilgili personele bildirilebilmelidir.
- Hazır durumuna alınan siparişler gerektiğinde geri alınabilmelidir.

## 5.3 Teslimat

- Hazır siparişlerin teslim edilme durumu takip edilebilmelidir.
- Teslim edilen siparişler yeniden hazırlanma sürecine dönmemelidir.
- Teslim işlemleri kayıt altına alınmalıdır.

---

# 6. Ödeme Yönetimi Kuralları

## 6.1 Ödeme Alma

- Açık adisyonlar üzerinden ödeme alınabilmelidir.
- Bir adisyon için birden fazla ödeme işlemi gerçekleştirilebilmelidir.
- Ödeme yöntemleri takip edilebilmelidir.
- Ödeme tutarları adisyon toplamıyla ilişkilendirilmelidir.

## 6.2 Parçalı Ödeme

- Bir adisyon birden fazla ödeme işlemiyle kapatılabilmelidir.
- Alınan toplam ödeme adisyon tutarını karşılamadan adisyon kapatılamamalıdır.
- Fazla ödeme durumunda uygulanacak kurallar ayrıca belirlenecektir.

## 6.3 Ödeme İptali ve İade

- Ödeme iptali ve iade işlemleri yetkilendirmeye tabi olmalıdır.
- Ödeme geçmişi korunmalıdır.
- İade işlemlerinin muhasebe ve adisyon üzerindeki etkileri ayrıca tanımlanacaktır.

---

# 7. Ürün ve Menü Yönetimi Kuralları

## 7.1 Ürün Yönetimi

- İşletme menüsüne ürün ekleyebilmelidir.
- Ürünlerin adı, fiyatı ve kategorisi bulunmalıdır.
- Ürünler aktif veya pasif duruma getirilebilmelidir.
- Pasif ürünler yeni siparişlere eklenememelidir.

## 7.2 Kategori Yönetimi

- Ürünler kategorilere ayrılabilmelidir.
- Kategoriler oluşturulabilmeli ve düzenlenebilmelidir.
- Pasif kategoriler üzerinden yeni sipariş oluşturulamamalıdır.

## 7.3 Fiyat Yönetimi

- Ürün fiyatları yetkili kullanıcılar tarafından değiştirilebilmelidir.
- Fiyat değişiklikleri geçmiş siparişlerin tutarlarını değiştirmemelidir.
- Sipariş oluşturulduğu andaki ürün fiyatı korunmalıdır.

---

# 8. Stok ve Reçete Yönetimi Kuralları

## 8.1 Stok Yönetimi

- İşletme stok takibini etkinleştirebilmeli veya devre dışı bırakabilmelidir.
- Stok kalemleri tanımlanabilmelidir.
- Stok miktarları takip edilebilmelidir.
- Stok hareketleri kayıt altına alınmalıdır.

## 8.2 Reçete Yönetimi

- Menü ürünlerine reçete tanımlanabilmelidir.
- Reçeteler bir veya daha fazla stok kalemi içerebilmelidir.
- Ürün satışı sonucunda stok tüketimi hesaplanabilmelidir.
- Reçete değişiklikleri geçmiş stok hareketlerini değiştirmemelidir.

## 8.3 Stok Düşümü

- Stok düşümünün adisyon kapanışında gerçekleştirilmesi hedeflenmektedir.
- İptal ve iade durumlarında stok üzerindeki etkiler ayrıca belirlenecektir.
- Stok miktarının yetersiz olması durumunda uygulanacak davranış tanımlanacaktır.

---

# 9. Müşteri Yönetimi ve Sadakat Kuralları

## 9.1 Müşteri Yönetimi

- İşletmeler müşteri kayıtları oluşturabilmelidir.
- Müşterilere ait temel bilgiler saklanabilmelidir.
- Müşteri geçmişi takip edilebilmelidir.

## 9.2 Sadakat Sistemi

- Müşterilerin tekrar ziyaretlerini takip edebilmek hedeflenmektedir.
- Puan, ödül veya kampanya sistemleri değerlendirilecektir.
- Sadakat programının işleyişi ilerleyen aşamalarda belirlenecektir.

---

# 10. Vardiya Yönetimi Kuralları

## 10.1 Vardiya İşlemleri

- Personel vardiya başlangıç ve bitiş işlemleri gerçekleştirebilmelidir.
- Vardiya kayıtları takip edilebilmelidir.
- Vardiya işlemlerinin kimler tarafından yapılabileceği belirlenmelidir.

## 10.2 Vardiya Raporları

- Vardiya bazlı satış ve işlem raporları oluşturulabilmesi değerlendirilecektir.
- Personel bazlı performans takibi yapılabilmesi hedeflenmektedir.

---

# 11. Kesinti ve Veri Güvenliği Kuralları

## 11.1 İnternet Kesintisi

- İnternet bağlantısının kesilmesi durumunda henüz sunucuya aktarılmamış kullanıcı işlemleri korunmalıdır.
- Bağlantı yeniden sağlandığında bekleyen işlemler merkezi sisteme aktarılabilmelidir.
- Senkronizasyon sırasında mükerrer kayıt oluşması önlenmelidir.

## 11.2 Elektrik Kesintisi

- Elektrik kesintisi nedeniyle cihazların kapanması durumunda yerel olarak kaydedilmiş işlemler korunmalıdır.
- Cihaz yeniden açıldığında senkronize edilmemiş kayıtlar erişilebilir olmalıdır.
- Elektrik ve internet bağlantısı yeniden sağlandığında bekleyen işlemler aktarılabilmelidir.
- Özel donanım satın alma zorunluluğu bulunmamalıdır.

## 11.3 Veri Güvenliği

- İşletmeler birbirlerinin verilerine erişememelidir.
- Kritik işlemlerin geçmişi korunmalıdır.
- Silme ve düzenleme işlemleri belirlenen yetki kurallarına tabi olmalıdır.
- Veri yedekleme ve geri yükleme kuralları ayrıca tanımlanmalıdır.

---

# 12. Doküman Durumu

Bu doküman sistemin temel iş kurallarını tanımlamak amacıyla hazırlanmış taslak niteliğindedir.

Henüz kesinleştirilmemiş kurallar ilgili bölümlerde açık bırakılmıştır.

Her iş kuralı değerlendirilerek onaylanacak, gerektiğinde güncellenecek veya kapsam dışına alınacaktır.