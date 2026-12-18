# Veritabanı Tabloları

## Genel Kararlar

- Veritabanı PostgreSQL'dir.
- Şema yalnızca Flyway migration dosyalarıyla (`backend/src/main/resources/db/migration`) yönetilir.
- Tüm birincil anahtarlar UUID tipindedir. Uygulanmış tablolarda kolon adı `uuid`'dir; ilişki tablolarında bileşik anahtar kullanılır.
- **Uygulanmış tablolar:** companies, users, roles, permissions, role_permissions, user_permissions, audit_logs. Diğer tablolar yalnızca plandır.
- Şirkete ait tablolar arası FK'ler `company_id` ile bileşiktir: kayıtlar şirket sınırını veritabanı seviyesinde de aşamaz.
- Tüm yabancı anahtarlar (FK), referans verdikleri birincil anahtarlarla aynı tipte, yani UUID'dir.
- Zaman alanları saat dilimi bilgisiyle (`TIMESTAMPTZ`) saklanır.

## 1. İşletme Yönetimi

**companies**
- `uuid` (PK)
- `company_name`
- `contact_email` (benzersiz, normalize edilmiş)
- `phone` (benzersiz, boş olabilir)
- `portal_address` (UUID, benzersiz; personel giriş adresi)
- `is_active` (silme işlemi soft delete'tir: kayıt silinmez, `false` yapılır)
- `created_at`, `updated_at` (TIMESTAMPTZ)

**tables**
- `id` (PK, UUID)
- `company_id` (FK, UUID → companies.id)

**users**
- `uuid` (PK)
- `company_id` (FK → companies)
- `username` (şirket içinde büyük/küçük harf duyarsız benzersiz)
- `password` (BCrypt)
- `token_version` (varsayılan 0; şifre değişince artar, eski JWT'leri geçersiz kılar)
- `role_id` (bileşik FK: `company_id, role_id` → roles)
- `created_by` (bileşik FK: `company_id, created_by` → users)
- `is_active`
- `created_at`, `updated_at` (TIMESTAMPTZ)

## 2. Rol ve Yetkilendirme

**roles**
- `uuid` (PK)
- `company_id` (FK → companies)
- `name` (şirket içinde büyük/küçük harf duyarsız benzersiz)

**permissions** (sistem kataloğu; yalnızca migration ile değişir)
- `uuid` (PK)
- `code` (benzersiz)
- `description`
- `module`
- `created_at` (TIMESTAMPTZ)

**role_permissions**
- PK: `role_id, permission_id`
- `company_id, role_id` (bileşik FK → roles, rol silinince silinir)
- `permission_id` (FK → permissions)

**user_permissions**
- PK: `user_id, permission_id` (aynı izin hem GRANT hem DENY olamaz)
- `company_id, user_id` (bileşik FK → users)
- `permission_id` (FK → permissions)
- `effect` (`GRANT` veya `DENY`)

**audit_logs** (yalnızca eklenir; trigger UPDATE ve DELETE'i reddeder)
- `uuid` (PK)
- `company_id` (FK → companies)
- `actor_user_id` (bileşik FK → users; şirket kaydında boştur)
- `action`, `entity_type`, `entity_id`
- `details` (JSON metni), `ip_address`
- `created_at` (TIMESTAMPTZ)

## 3. Ürün ve Hazırlık Yönetimi

**preparation_units**
- `id` (PK, UUID)
- `preparation_unit`
- `company_id` (FK, UUID → companies.id)

**categories**
- `id` (PK, UUID)
- `preparation_units_id` (FK, UUID → preparation_units.id)
- `category_name`
- `company_id` (FK, UUID → companies.id)

**products**
- `id` (PK, UUID)
- `category_id` (FK, UUID → categories.id)
- `company_id` (FK, UUID → companies.id)
- `product_name`
- `product_price`
- `track_stock`
- `is_active`

## 4. Stok Yönetimi

**stock_items**
- `id` (PK, UUID)
- `company_id` (FK, UUID → companies.id)
- `name`
- `quantity`
- `unit`

**stock_movements**
- `id` (PK, UUID)
- `stock_item_id` (FK, UUID → stock_items.id)
- `movement_type`
- `quantity`
- `description`
- `created_by` (FK, UUID → users.id)
- `created_at` (TIMESTAMPTZ)

## 5. Reçete Yönetimi

**recipes**
- `id` (PK, UUID)
- `product_id` (FK, UUID → products.id)
- `recipe_name`

**recipe_items**
- `recipe_id` (FK, UUID → recipes.id)
- `stock_item_id` (FK, UUID → stock_items.id)
- `quantity`

## 6. Adisyon ve Sipariş Yönetimi

**bills**
- `id` (PK, UUID)
- `company_id` (FK, UUID → companies.id)
- `table_id` (FK, UUID → tables.id)
- `status`
- `total_amount`
- `paid_amount`
- `remaining_amount`

**orders**
- `id` (PK, UUID)
- `bill_id` (FK, UUID → bills.id)
- `company_id` (FK, UUID → companies.id)

**order_items**
- `id` (PK, UUID)
- `order_id` (FK, UUID → orders.id)
- `product_id` (FK, UUID → products.id)
- `company_id` (FK, UUID → companies.id)
- `quantity`
- `unit_price`
- `total_amount`
- `status`
- `created_at` (TIMESTAMPTZ)
- `updated_at` (TIMESTAMPTZ)

## 7. Ödeme Yönetimi

**payments**
- `id` (PK, UUID)
- `bill_id` (FK, UUID → bills.id)
- `company_id` (FK, UUID → companies.id)
- `amount`
- `payment_method`
- `created_at` (TIMESTAMPTZ)