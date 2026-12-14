CREATE TABLE app.content_depth (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    content_id UUID NOT NULL,
    code VARCHAR(40) NOT NULL,
    name VARCHAR(100) NOT NULL,
    sequence_order INTEGER NOT NULL,
    description VARCHAR(1000),
    mastery_criteria VARCHAR(2000),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_content_depth_id_owner UNIQUE (id, owner_id),
    CONSTRAINT uq_content_depth_content_code UNIQUE (content_id, code),
    CONSTRAINT fk_content_depth_content FOREIGN KEY (content_id, owner_id)
        REFERENCES app.learning_content(id, owner_id)
);
CREATE INDEX ix_content_depth_content_order ON app.content_depth(owner_id, content_id, sequence_order);

CREATE TABLE app.content_depth_objective (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    depth_id UUID NOT NULL,
    description VARCHAR(1000) NOT NULL,
    sequence_order INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_depth_objective_depth FOREIGN KEY (depth_id, owner_id)
        REFERENCES app.content_depth(id, owner_id)
);
CREATE INDEX ix_depth_objective_order ON app.content_depth_objective(owner_id, depth_id, sequence_order);

CREATE TABLE app.content_depth_prerequisite (
    owner_id UUID NOT NULL,
    prerequisite_depth_id UUID NOT NULL,
    depth_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (owner_id, prerequisite_depth_id, depth_id),
    CONSTRAINT ck_depth_prerequisite_not_self CHECK (prerequisite_depth_id <> depth_id),
    CONSTRAINT fk_depth_prerequisite_source FOREIGN KEY (prerequisite_depth_id, owner_id)
        REFERENCES app.content_depth(id, owner_id),
    CONSTRAINT fk_depth_prerequisite_target FOREIGN KEY (depth_id, owner_id)
        REFERENCES app.content_depth(id, owner_id)
);
CREATE INDEX ix_depth_prerequisite_target ON app.content_depth_prerequisite(owner_id, depth_id);
