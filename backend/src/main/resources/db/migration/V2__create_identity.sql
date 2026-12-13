CREATE TABLE app.identity_bootstrap_lock (
    id SMALLINT PRIMARY KEY CHECK (id = 1)
);
INSERT INTO app.identity_bootstrap_lock (id) VALUES (1);

CREATE TABLE app.user_account (
    id UUID PRIMARY KEY,
    email VARCHAR(320) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE UNIQUE INDEX uq_user_account_email_lower ON app.user_account (LOWER(email));
