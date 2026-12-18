ALTER TABLE companies
    ADD column portal_address UUID;

UPDATE companies
SET portal_address=gen_random_uuid()
WHERE portal_address is null;

ALTER TABLE companies
ALTER COLUMN portal_address SET NOT NULL;

ALTER TABLE companies
ALTER COLUMN portal_address SET DEFAULT gen_random_uuid();

ALTER TABLE companies
ADD CONSTRAINT uk_companies_portal_address
UNIQUE (portal_address);

