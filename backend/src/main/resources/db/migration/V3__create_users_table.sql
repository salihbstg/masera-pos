CREATE TABLE users
(
    uuid       UUID PRIMARY KEY,
    company_id UUID         NOT NULL,
    username   varchar(50)  NOT NULL,
    password   varchar(100) NOT NULL,
    role_id    UUID         NOT NULL,
    created_by UUID,
    is_active  BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL,

    constraint fk_users_company
        FOREIGN KEY (company_id)
            REFERENCES companies (uuid),
    constraint fk_users_company_role
        FOREIGN KEY (company_id, role_id)
            REFERENCES roles (company_id, uuid),
    constraint fk_users_user
        FOREIGN KEY (created_by)
            REFERENCES users (uuid),
    constraint uk_user_company_username
        UNIQUE (company_id, username)
);
