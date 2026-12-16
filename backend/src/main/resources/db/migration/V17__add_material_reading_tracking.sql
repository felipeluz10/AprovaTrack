CREATE TABLE app.material_reading_position (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    material_id UUID NOT NULL,
    content_id UUID,
    page_number INTEGER,
    locator VARCHAR(1000),
    progress_percent SMALLINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_reading_position_page CHECK (page_number IS NULL OR page_number > 0),
    CONSTRAINT ck_reading_position_percent CHECK (progress_percent BETWEEN 0 AND 100),
    CONSTRAINT fk_reading_position_material FOREIGN KEY (material_id, owner_id) REFERENCES app.study_material(id, owner_id),
    CONSTRAINT fk_reading_position_content FOREIGN KEY (content_id, owner_id) REFERENCES app.learning_content(id, owner_id)
);
CREATE UNIQUE INDEX uq_reading_position_global ON app.material_reading_position(owner_id, material_id) WHERE content_id IS NULL;
CREATE UNIQUE INDEX uq_reading_position_content ON app.material_reading_position(owner_id, material_id, content_id) WHERE content_id IS NOT NULL;
CREATE INDEX ix_reading_position_owner_material ON app.material_reading_position(owner_id, material_id);

CREATE TABLE app.material_reading_session (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    material_id UUID NOT NULL,
    content_id UUID,
    status VARCHAR(20) NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    paused_at TIMESTAMPTZ,
    ended_at TIMESTAMPTZ,
    CONSTRAINT ck_reading_session_status CHECK (status IN ('RUNNING','PAUSED','COMPLETED')),
    CONSTRAINT fk_reading_session_material FOREIGN KEY (material_id, owner_id) REFERENCES app.study_material(id, owner_id),
    CONSTRAINT fk_reading_session_content FOREIGN KEY (content_id, owner_id) REFERENCES app.learning_content(id, owner_id)
);
CREATE INDEX ix_reading_session_owner_material ON app.material_reading_session(owner_id, material_id, started_at DESC);
CREATE UNIQUE INDEX uq_reading_session_running_owner ON app.material_reading_session(owner_id) WHERE status='RUNNING';

CREATE TABLE app.material_reading_segment (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    session_id UUID NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    ended_at TIMESTAMPTZ,
    CONSTRAINT fk_reading_segment_session FOREIGN KEY (session_id) REFERENCES app.material_reading_session(id)
);
CREATE INDEX ix_reading_segment_session ON app.material_reading_segment(owner_id, session_id);

CREATE TABLE app.material_annotation (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    material_id UUID NOT NULL,
    content_id UUID,
    page_number INTEGER,
    locator VARCHAR(1000),
    body TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    archived_at TIMESTAMPTZ,
    CONSTRAINT ck_material_annotation_page CHECK (page_number IS NULL OR page_number > 0),
    CONSTRAINT fk_material_annotation_material FOREIGN KEY (material_id, owner_id) REFERENCES app.study_material(id, owner_id),
    CONSTRAINT fk_material_annotation_content FOREIGN KEY (content_id, owner_id) REFERENCES app.learning_content(id, owner_id)
);
CREATE INDEX ix_material_annotation_context ON app.material_annotation(owner_id, material_id, content_id, page_number) WHERE archived_at IS NULL;
