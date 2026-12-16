CREATE TABLE companies
(
    uuid            UUID primary key     DEFAULT gen_random_uuid(),
    company_name  varchar(50) NOT NULL,
    contact_email varchar(50) NOT NULL UNIQUE,
    phone         varchar(13) UNIQUE,
    is_active     BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);