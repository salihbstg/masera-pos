CREATE TABLE audit_logs
(
    uuid          UUID PRIMARY KEY,
    company_id    UUID        NOT NULL,
    -- Şirket kaydı sırasında henüz kimliği doğrulanmış kullanıcı olmadığı için boş olabilir.
    actor_user_id UUID,
    action        varchar(50) NOT NULL,
    entity_type   varchar(30) NOT NULL,
    entity_id     UUID        NOT NULL,
    -- JSON metni. Şifre, token ve kişisel veri yazılmaz.
    details       TEXT,
    ip_address    varchar(45),
    created_at    TIMESTAMPTZ NOT NULL,

    constraint fk_audit_logs_company
        FOREIGN KEY (company_id) REFERENCES companies (uuid),
    constraint fk_audit_logs_actor
        FOREIGN KEY (company_id, actor_user_id) REFERENCES users (company_id, uuid)
);
CREATE INDEX ix_audit_logs_company_created ON audit_logs (company_id, created_at DESC);
CREATE INDEX ix_audit_logs_company_entity ON audit_logs (company_id, entity_type, entity_id);
CREATE INDEX ix_audit_logs_company_actor ON audit_logs (company_id, actor_user_id);

-- Kayıtlar yalnızca eklenir: uygulama hatası da olsa değiştirilemez veya silinemez.
CREATE FUNCTION reject_audit_log_change() RETURNS trigger AS
$$
BEGIN
    RAISE EXCEPTION 'audit_logs kayıtları değiştirilemez veya silinemez';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_audit_logs_immutable
    BEFORE UPDATE OR DELETE
    ON audit_logs
    FOR EACH ROW
EXECUTE FUNCTION reject_audit_log_change();
