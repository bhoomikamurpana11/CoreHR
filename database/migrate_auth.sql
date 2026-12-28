-- Apply ONCE to the previous schema, after backup.
-- Names must be unique before enabling company-name sign-in.
-- Review the result of the following query and resolve duplicates first.
SELECT CONVERT(TRIM(company_name) USING utf8mb4) COLLATE utf8mb4_unicode_ci AS login_name, COUNT(*) AS total
FROM companies GROUP BY login_name HAVING COUNT(*) > 1;

-- Stop if duplicates exist. This migration does NOT invent or reveal passwords for old accounts.
-- Existing rows have NULL password_hash and cannot authenticate until provisioned securely.
ALTER TABLE companies
    MODIFY company_name VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
    ADD COLUMN password_hash VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD COLUMN password_change_recommended BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN credential_version BIGINT NOT NULL DEFAULT 0,
    ADD UNIQUE KEY uq_company_name (company_name);
-- Ensure the previous unique email index is still present (schema.sql v1 declared it UNIQUE).
