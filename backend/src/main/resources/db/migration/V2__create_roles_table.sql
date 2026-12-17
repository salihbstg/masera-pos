CREATE TABLE roles
(
    uuid       UUID PRIMARY KEY,
    company_id UUID        NOT NULL,
    name       varchar(50) NOT NULL,

    constraint fk_roles_company
        FOREIGN KEY (company_id)
            REFERENCES companies (uuid),
    constraint uk_role_company_name
        UNIQUE (company_id, name),
    constraint uk_roles_company_uuid
        UNIQUE (company_id, uuid)
);