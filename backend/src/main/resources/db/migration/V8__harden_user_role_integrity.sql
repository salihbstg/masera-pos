-- 1) created_by yalnızca aynı şirketin kullanıcısı olabilir (önceki FK şirketi kontrol etmiyordu).
ALTER TABLE users
    ADD CONSTRAINT fk_users_company_created_by
        FOREIGN KEY (company_id, created_by) REFERENCES users (company_id, uuid);
ALTER TABLE users
    DROP CONSTRAINT fk_users_user;

-- 2) Büyük/küçük harf duyarsız benzersizlik: eşzamanlı isteklerde uygulama kontrolü tek başına yetmez.
--    İfade, repository sorgularındaki ile birebir aynıdır (I/İ -> i, sonra lower): DB dil ayarından bağımsızdır.
--    Çakışan veri varsa migration durur; hiçbir kayıt sessizce değiştirilmez.
CREATE UNIQUE INDEX uk_users_company_username_ci
    ON users (company_id, lower(translate(username, 'Iİ', 'ii')));
CREATE UNIQUE INDEX uk_roles_company_name_ci
    ON roles (company_id, lower(translate(name, 'Iİ', 'ii')));

-- 3) FK kolon indeksleri (rol silme kontrolü ve created_by).
CREATE INDEX ix_users_company_role ON users (company_id, role_id);
CREATE INDEX ix_users_role ON users (role_id);
CREATE INDEX ix_users_company_created_by ON users (company_id, created_by);
