CREATE TABLE app.study_review (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    content_id UUID NOT NULL,
    source_activity_id UUID,
    due_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    modality VARCHAR(20) NOT NULL,
    interval_days INTEGER NOT NULL DEFAULT 1,
    rationale VARCHAR(500) NOT NULL,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_study_review_id_owner UNIQUE(id,owner_id),
    CONSTRAINT fk_study_review_content FOREIGN KEY(content_id,owner_id) REFERENCES app.learning_content(id,owner_id),
    CONSTRAINT fk_study_review_activity FOREIGN KEY(source_activity_id,owner_id) REFERENCES app.study_activity(id,owner_id),
    CONSTRAINT ck_study_review_status CHECK(status IN ('PENDING','COMPLETED','POSTPONED','CANCELED')),
    CONSTRAINT ck_study_review_modality CHECK(modality IN ('REREADING','ACTIVE_RECALL','QUESTIONS','FLASHCARDS')),
    CONSTRAINT ck_study_review_interval CHECK(interval_days BETWEEN 1 AND 45),
    CONSTRAINT ck_study_review_completion CHECK((status='COMPLETED' AND completed_at IS NOT NULL) OR status<>'COMPLETED')
);
CREATE INDEX ix_study_review_due ON app.study_review(owner_id,status,due_date);

CREATE TABLE app.study_review_attempt (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    review_id UUID NOT NULL,
    performance SMALLINT NOT NULL,
    difficulty SMALLINT NOT NULL,
    confidence SMALLINT NOT NULL,
    question_count INTEGER NOT NULL DEFAULT 0,
    correct_count INTEGER NOT NULL DEFAULT 0,
    duration_minutes INTEGER NOT NULL DEFAULT 0,
    notes VARCHAR(1500),
    attempted_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_study_review_attempt_review FOREIGN KEY(review_id,owner_id) REFERENCES app.study_review(id,owner_id),
    CONSTRAINT ck_study_review_attempt_scale CHECK(performance BETWEEN 1 AND 5 AND difficulty BETWEEN 1 AND 5 AND confidence BETWEEN 1 AND 5),
    CONSTRAINT ck_study_review_attempt_counts CHECK(question_count>=0 AND correct_count>=0 AND correct_count<=question_count),
    CONSTRAINT ck_study_review_attempt_duration CHECK(duration_minutes>=0)
);
CREATE INDEX ix_study_review_attempt_review ON app.study_review_attempt(owner_id,review_id,attempted_at);
