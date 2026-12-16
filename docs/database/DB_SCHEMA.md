# Veritabanı Tabloları

## Genel Kararlar

- Veritabanı PostgreSQL'dir.
- Şema yalnızca Flyway migration dosyalarıyla (`backend/src/main/resources/db/migration`) yönetilir.
- Tüm birincil anahtarlar (`id`) UUID tipindedir.
- Tüm yabancı anahtarlar (FK), referans verdikleri birincil anahtarlarla aynı tipte, yani UUID'dir.
- Zaman alanları saat dilimi bilgisiyle (`TIMESTAMPTZ`) saklanır.

## 1. İşletme Yönetimi

**companies**
- `id` (PK, UUID)
- `company_name`
- `email` 
- `is_active` (silme işlemi soft delete'tir: kayıt silinmez, `false` yapılır)
- `created_at` (TIMESTAMPTZ)
- `updated_at` (TIMESTAMPTZ)

**tables**
- `id` (PK, UUID)
- `company_id` (FK, UUID → companies.id)

**users**
- `id` (PK, UUID)
- `company_id` (FK, UUID → companies.id)
- `username`
- `password`
- `role_id` (FK, UUID → roles.id)
- `created_by` (FK, UUID → users.id)
- `is_active`
- `created_at` (TIMESTAMPTZ)
- `updated_at` (TIMESTAMPTZ)

## 2. Rol ve Yetkilendirme

**roles**
- `id` (PK, UUID)
- `company_id` (FK, UUID → companies.id)
- `name`

**permissions**
- `id` (PK, UUID)
- `permission`

**role_permissions**
- `role_id` (FK, UUID → roles.id)
- `permission_id` (FK, UUID → permissions.id)

**user_permissions**
- `user_id` (FK, UUID → users.id)
- `permission_id` (FK, UUID → permissions.id)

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