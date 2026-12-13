CREATE TABLE app.category (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES app.user_account(id),
    name VARCHAR(120) NOT NULL,
    description VARCHAR(1000),
    archived_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_category_id_owner UNIQUE (id, owner_id)
);
CREATE UNIQUE INDEX uq_category_owner_active_name
    ON app.category(owner_id, LOWER(name)) WHERE archived_at IS NULL;

CREATE TABLE app.discipline (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES app.user_account(id),
    name VARCHAR(120) NOT NULL,
    description VARCHAR(1000),
    archived_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_discipline_id_owner UNIQUE (id, owner_id)
);
CREATE UNIQUE INDEX uq_discipline_owner_active_name
    ON app.discipline(owner_id, LOWER(name)) WHERE archived_at IS NULL;

CREATE TABLE app.category_discipline (
    user_id UUID NOT NULL REFERENCES app.user_account(id),
    category_id UUID NOT NULL,
    discipline_id UUID NOT NULL,
    PRIMARY KEY (user_id, category_id, discipline_id),
    CONSTRAINT fk_category_discipline_category
        FOREIGN KEY (category_id, user_id) REFERENCES app.category(id, owner_id),
    CONSTRAINT fk_category_discipline_discipline
        FOREIGN KEY (discipline_id, user_id) REFERENCES app.discipline(id, owner_id)
);
CREATE INDEX ix_category_discipline_discipline
    ON app.category_discipline(user_id, discipline_id);
