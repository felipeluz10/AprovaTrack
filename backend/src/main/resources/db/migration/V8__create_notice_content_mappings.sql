ALTER TABLE app.content_depth
    ADD CONSTRAINT uq_content_depth_id_content_owner UNIQUE (id,content_id,owner_id);

CREATE TABLE app.notice_item_content_mapping (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    notice_version_id UUID NOT NULL,
    notice_item_id UUID NOT NULL,
    content_id UUID NOT NULL,
    required_depth_id UUID,
    importance_weight NUMERIC(10,4),
    mapping_status VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED',
    mapping_origin VARCHAR(20) NOT NULL DEFAULT 'MANUAL',
    confidence NUMERIC(4,3),
    notes VARCHAR(2000),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_notice_item_content_mapping UNIQUE (owner_id,notice_item_id,content_id),
    CONSTRAINT uq_notice_item_content_mapping_id_owner UNIQUE (id,owner_id),
    CONSTRAINT fk_mapping_notice_item FOREIGN KEY (notice_item_id,notice_version_id,owner_id)
        REFERENCES app.notice_item(id,version_id,owner_id),
    CONSTRAINT fk_mapping_content FOREIGN KEY (content_id,owner_id)
        REFERENCES app.learning_content(id,owner_id),
    CONSTRAINT fk_mapping_required_depth FOREIGN KEY (required_depth_id,content_id,owner_id)
        REFERENCES app.content_depth(id,content_id,owner_id),
    CONSTRAINT ck_mapping_status CHECK (mapping_status IN ('SUGGESTED','CONFIRMED','REJECTED')),
    CONSTRAINT ck_mapping_origin CHECK (mapping_origin IN ('MANUAL','SYSTEM')),
    CONSTRAINT ck_mapping_importance CHECK (importance_weight IS NULL OR importance_weight >= 0),
    CONSTRAINT ck_mapping_confidence CHECK (confidence IS NULL OR confidence BETWEEN 0 AND 1)
);
CREATE INDEX ix_notice_mapping_item ON app.notice_item_content_mapping(owner_id,notice_version_id,notice_item_id);
CREATE INDEX ix_notice_mapping_content ON app.notice_item_content_mapping(owner_id,content_id);
