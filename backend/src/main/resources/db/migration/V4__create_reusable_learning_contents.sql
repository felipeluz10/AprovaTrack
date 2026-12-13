CREATE TABLE app.learning_content (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES app.user_account(id),
    name VARCHAR(180) NOT NULL,
    description VARCHAR(2000),
    archived_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_learning_content_id_owner UNIQUE (id, owner_id)
);
CREATE UNIQUE INDEX uq_learning_content_owner_active_name
    ON app.learning_content(owner_id, LOWER(name)) WHERE archived_at IS NULL;

CREATE TABLE app.discipline_content (
    user_id UUID NOT NULL REFERENCES app.user_account(id),
    discipline_id UUID NOT NULL,
    content_id UUID NOT NULL,
    PRIMARY KEY (user_id, discipline_id, content_id),
    CONSTRAINT fk_discipline_content_discipline
        FOREIGN KEY (discipline_id, user_id) REFERENCES app.discipline(id, owner_id),
    CONSTRAINT fk_discipline_content_content
        FOREIGN KEY (content_id, user_id) REFERENCES app.learning_content(id, owner_id)
);
CREATE INDEX ix_discipline_content_content
    ON app.discipline_content(user_id, content_id);

CREATE TABLE app.content_hierarchy (
    user_id UUID NOT NULL REFERENCES app.user_account(id),
    parent_content_id UUID NOT NULL,
    child_content_id UUID NOT NULL,
    PRIMARY KEY (user_id, parent_content_id, child_content_id),
    CONSTRAINT ck_content_hierarchy_not_self CHECK (parent_content_id <> child_content_id),
    CONSTRAINT fk_content_hierarchy_parent
        FOREIGN KEY (parent_content_id, user_id) REFERENCES app.learning_content(id, owner_id),
    CONSTRAINT fk_content_hierarchy_child
        FOREIGN KEY (child_content_id, user_id) REFERENCES app.learning_content(id, owner_id)
);
CREATE INDEX ix_content_hierarchy_child
    ON app.content_hierarchy(user_id, child_content_id);
