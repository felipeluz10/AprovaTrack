CREATE TABLE app.study_material (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    title VARCHAR(240) NOT NULL,
    material_type VARCHAR(30) NOT NULL,
    author_organization VARCHAR(180),
    description VARCHAR(2000),
    external_url VARCHAR(2000),
    edition_version VARCHAR(120),
    language_code VARCHAR(20),
    notes TEXT,
    archived_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_study_material_id_owner UNIQUE (id, owner_id),
    CONSTRAINT fk_study_material_owner FOREIGN KEY (owner_id) REFERENCES app.user_account(id),
    CONSTRAINT ck_study_material_type CHECK (material_type IN ('BOOK','CHAPTER','HANDOUT','VIDEO','COURSE','ARTICLE','DOCUMENTATION','EXTERNAL_LINK'))
);
CREATE INDEX ix_study_material_owner_type ON app.study_material(owner_id, material_type, archived_at);
CREATE INDEX ix_study_material_owner_title ON app.study_material(owner_id, title);

CREATE TABLE app.content_material (
    owner_id UUID NOT NULL,
    content_id UUID NOT NULL,
    material_id UUID NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'COMPLEMENTARY',
    sequence_order INTEGER NOT NULL DEFAULT 0,
    recommendation_note VARCHAR(1000),
    removed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (owner_id, content_id, material_id),
    CONSTRAINT ck_content_material_role CHECK (role IN ('MAIN','COMPLEMENTARY')),
    CONSTRAINT fk_content_material_content FOREIGN KEY (content_id, owner_id) REFERENCES app.learning_content(id, owner_id),
    CONSTRAINT fk_content_material_material FOREIGN KEY (material_id, owner_id) REFERENCES app.study_material(id, owner_id)
);
CREATE INDEX ix_content_material_active ON app.content_material(owner_id, content_id, sequence_order) WHERE removed_at IS NULL;

CREATE TABLE app.depth_material (
    owner_id UUID NOT NULL,
    depth_id UUID NOT NULL,
    material_id UUID NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'COMPLEMENTARY',
    sequence_order INTEGER NOT NULL DEFAULT 0,
    recommendation_note VARCHAR(1000),
    removed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (owner_id, depth_id, material_id),
    CONSTRAINT ck_depth_material_role CHECK (role IN ('MAIN','COMPLEMENTARY')),
    CONSTRAINT fk_depth_material_depth FOREIGN KEY (depth_id, owner_id) REFERENCES app.content_depth(id, owner_id),
    CONSTRAINT fk_depth_material_material FOREIGN KEY (material_id, owner_id) REFERENCES app.study_material(id, owner_id)
);
CREATE INDEX ix_depth_material_active ON app.depth_material(owner_id, depth_id, sequence_order) WHERE removed_at IS NULL;

CREATE TABLE app.material_progress (
    owner_id UUID NOT NULL,
    material_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'NOT_STARTED',
    progress_percent SMALLINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (owner_id, material_id),
    CONSTRAINT ck_material_progress_status CHECK (status IN ('NOT_STARTED','IN_PROGRESS','COMPLETED')),
    CONSTRAINT ck_material_progress_percent CHECK (progress_percent BETWEEN 0 AND 100),
    CONSTRAINT ck_material_progress_consistency CHECK (
      (status='NOT_STARTED' AND progress_percent=0) OR
      (status='IN_PROGRESS' AND progress_percent BETWEEN 1 AND 99) OR
      (status='COMPLETED' AND progress_percent=100)
    ),
    CONSTRAINT fk_material_progress_material FOREIGN KEY (material_id, owner_id) REFERENCES app.study_material(id, owner_id)
);

CREATE TABLE app.content_material_progress (
    owner_id UUID NOT NULL,
    content_id UUID NOT NULL,
    material_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'NOT_STARTED',
    progress_percent SMALLINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (owner_id, content_id, material_id),
    CONSTRAINT ck_content_material_progress_status CHECK (status IN ('NOT_STARTED','IN_PROGRESS','COMPLETED')),
    CONSTRAINT ck_content_material_progress_percent CHECK (progress_percent BETWEEN 0 AND 100),
    CONSTRAINT ck_content_material_progress_consistency CHECK (
      (status='NOT_STARTED' AND progress_percent=0) OR
      (status='IN_PROGRESS' AND progress_percent BETWEEN 1 AND 99) OR
      (status='COMPLETED' AND progress_percent=100)
    ),
    CONSTRAINT fk_content_material_progress_content FOREIGN KEY (content_id, owner_id) REFERENCES app.learning_content(id, owner_id),
    CONSTRAINT fk_content_material_progress_material FOREIGN KEY (material_id, owner_id) REFERENCES app.study_material(id, owner_id)
);
CREATE INDEX ix_content_material_progress_content ON app.content_material_progress(owner_id, content_id);
