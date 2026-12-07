ALTER TABLE auth_users
    ADD COLUMN partner_code VARCHAR(128);

CREATE UNIQUE INDEX uk_auth_users_partner_code
    ON auth_users (partner_code)
    WHERE partner_code IS NOT NULL;
