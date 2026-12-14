CREATE TABLE app.contest (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    name VARCHAR(240) NOT NULL,
    organization VARCHAR(180),
    position_title VARCHAR(180),
    examining_board VARCHAR(180),
    sphere VARCHAR(40),
    location VARCHAR(180),
    administrative_status VARCHAR(40) NOT NULL DEFAULT 'IN_STUDY',
    strategic_priority SMALLINT NOT NULL DEFAULT 3,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    archived_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_contest_id_owner UNIQUE (id, owner_id),
    CONSTRAINT fk_contest_owner FOREIGN KEY (owner_id) REFERENCES app.user_account(id),
    CONSTRAINT ck_contest_status CHECK (administrative_status IN ('IN_STUDY','NOTICE_PUBLISHED','APPLICATIONS_OPEN','EXAM_SCHEDULED','COMPLETED','CANCELED')),
    CONSTRAINT ck_contest_priority CHECK (strategic_priority BETWEEN 1 AND 5)
);
CREATE UNIQUE INDEX uq_contest_primary_per_owner ON app.contest(owner_id) WHERE is_primary=TRUE AND archived_at IS NULL;
CREATE INDEX ix_contest_owner_status ON app.contest(owner_id,administrative_status,archived_at);

CREATE TABLE app.notice (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    contest_id UUID NOT NULL,
    title VARCHAR(240) NOT NULL,
    notice_number VARCHAR(80),
    publication_year SMALLINT,
    source_url VARCHAR(2000),
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_notice_id_owner UNIQUE (id,owner_id),
    CONSTRAINT fk_notice_contest FOREIGN KEY (contest_id,owner_id) REFERENCES app.contest(id,owner_id)
);
CREATE INDEX ix_notice_contest ON app.notice(owner_id,contest_id);

CREATE TABLE app.notice_version (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    notice_id UUID NOT NULL,
    version_number INTEGER NOT NULL,
    version_label VARCHAR(120),
    publication_date DATE,
    source_url VARCHAR(2000),
    notes TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ,
    CONSTRAINT uq_notice_version_id_owner UNIQUE (id,owner_id),
    CONSTRAINT uq_notice_version_number UNIQUE (notice_id,version_number),
    CONSTRAINT fk_notice_version_notice FOREIGN KEY (notice_id,owner_id) REFERENCES app.notice(id,owner_id),
    CONSTRAINT ck_notice_version_status CHECK (status IN ('DRAFT','PUBLISHED'))
);
CREATE INDEX ix_notice_version_notice ON app.notice_version(owner_id,notice_id,version_number DESC);

CREATE TABLE app.notice_item (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    version_id UUID NOT NULL,
    parent_item_id UUID,
    stable_key VARCHAR(180),
    item_type VARCHAR(30) NOT NULL DEFAULT 'TOPIC',
    original_text TEXT NOT NULL,
    weight NUMERIC(10,4),
    sequence_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_notice_item_id_version_owner UNIQUE (id,version_id,owner_id),
    CONSTRAINT fk_notice_item_version FOREIGN KEY (version_id,owner_id) REFERENCES app.notice_version(id,owner_id),
    CONSTRAINT fk_notice_item_parent FOREIGN KEY (parent_item_id,version_id,owner_id) REFERENCES app.notice_item(id,version_id,owner_id),
    CONSTRAINT ck_notice_item_not_self CHECK (parent_item_id IS NULL OR parent_item_id <> id),
    CONSTRAINT ck_notice_item_type CHECK (item_type IN ('DISCIPLINE','SECTION','TOPIC','SUBTOPIC','OTHER')),
    CONSTRAINT ck_notice_item_weight CHECK (weight IS NULL OR weight >= 0)
);
CREATE UNIQUE INDEX uq_notice_item_stable_key ON app.notice_item(version_id,stable_key) WHERE stable_key IS NOT NULL;
CREATE INDEX ix_notice_item_tree ON app.notice_item(owner_id,version_id,parent_item_id,sequence_order);
