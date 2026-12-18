-- İzin kataloğu sistem tarafından yönetilir: yeni izinler yalnızca migration ile eklenir.
CREATE TABLE permissions
(
    uuid        UUID PRIMARY KEY      DEFAULT gen_random_uuid(),
    code        varchar(60)  NOT NULL,
    description varchar(200) NOT NULL,
    module      varchar(30)  NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    constraint uk_permissions_code UNIQUE (code)
);

-- Bileşik FK hedefleri: rol/kullanıcı atamasının şirketi ile rolün/kullanıcının şirketi aynı olmak zorundadır.
ALTER TABLE users
    ADD CONSTRAINT uk_users_company_uuid UNIQUE (company_id, uuid);

CREATE TABLE role_permissions
(
    role_id       UUID NOT NULL,
    permission_id UUID NOT NULL,
    company_id    UUID NOT NULL,

    constraint pk_role_permissions PRIMARY KEY (role_id, permission_id),
    constraint fk_role_permissions_role
        FOREIGN KEY (company_id, role_id) REFERENCES roles (company_id, uuid) ON DELETE CASCADE,
    constraint fk_role_permissions_permission
        FOREIGN KEY (permission_id) REFERENCES permissions (uuid)
);
CREATE INDEX ix_role_permissions_company_role ON role_permissions (company_id, role_id);
CREATE INDEX ix_role_permissions_permission ON role_permissions (permission_id);

-- Birincil anahtar, aynı kullanıcı ve izin için GRANT ile DENY'ın birlikte bulunmasını engeller.
CREATE TABLE user_permissions
(
    user_id       UUID       NOT NULL,
    permission_id UUID       NOT NULL,
    company_id    UUID       NOT NULL,
    effect        varchar(5) NOT NULL,

    constraint pk_user_permissions PRIMARY KEY (user_id, permission_id),
    constraint ck_user_permissions_effect CHECK (effect IN ('GRANT', 'DENY')),
    constraint fk_user_permissions_user
        FOREIGN KEY (company_id, user_id) REFERENCES users (company_id, uuid) ON DELETE CASCADE,
    constraint fk_user_permissions_permission
        FOREIGN KEY (permission_id) REFERENCES permissions (uuid)
);
CREATE INDEX ix_user_permissions_company_user ON user_permissions (company_id, user_id);
CREATE INDEX ix_user_permissions_permission ON user_permissions (permission_id);

INSERT INTO permissions (code, module, description)
VALUES ('COMPANY_READ', 'COMPANY', 'Şirket bilgilerini görüntüleme'),
       ('COMPANY_UPDATE', 'COMPANY', 'Şirket bilgilerini değiştirme'),
       ('COMPANY_DEACTIVATE', 'COMPANY', 'Şirketi pasifleştirme'),
       ('COMPANY_ACTIVATE', 'COMPANY', 'Pasif şirketi aktifleştirme'),
       ('USER_READ', 'USER', 'Kullanıcıları ve izinlerini görüntüleme'),
       ('USER_CREATE', 'USER', 'Kullanıcı oluşturma'),
       ('USER_UPDATE', 'USER', 'Kullanıcı bilgilerini, rolünü ve şifresini değiştirme'),
       ('USER_DEACTIVATE', 'USER', 'Kullanıcı pasifleştirme'),
       ('USER_ACTIVATE', 'USER', 'Kullanıcı aktifleştirme'),
       ('USER_PERMISSION_MANAGE', 'USER', 'Kullanıcıya özel izin verme ve reddetme'),
       ('ROLE_READ', 'ROLE', 'Rolleri ve rol izinlerini görüntüleme'),
       ('ROLE_CREATE', 'ROLE', 'Rol oluşturma'),
       ('ROLE_UPDATE', 'ROLE', 'Rol adını değiştirme'),
       ('ROLE_DELETE', 'ROLE', 'Rol silme'),
       ('ROLE_PERMISSION_MANAGE', 'ROLE', 'Rolün izinlerini değiştirme'),
       ('PERMISSION_READ', 'PERMISSION', 'İzin kataloğunu görüntüleme'),
       ('AUDIT_READ', 'AUDIT', 'Şirketin işlem kayıtlarını görüntüleme');

-- Mevcut şirketlerin OWNER rolü bugüne kadar her işlemi yapabiliyordu: erişimleri kesilmesin diye tüm izinler verilir.
-- Diğer mevcut roller bilerek izinsiz başlar (güvenli varsayılan); izinleri şirket yöneticisi atar.
INSERT INTO role_permissions (role_id, permission_id, company_id)
SELECT r.uuid, p.uuid, r.company_id
FROM roles r
         CROSS JOIN permissions p
WHERE r.name = 'OWNER';
