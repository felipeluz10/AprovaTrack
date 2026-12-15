CREATE TABLE app.activity_question_result (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    activity_id UUID NOT NULL,
    content_id UUID NOT NULL,
    question_count INTEGER NOT NULL,
    correct_count INTEGER NOT NULL,
    incorrect_count INTEGER NOT NULL,
    source VARCHAR(160),
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_activity_question_result_activity FOREIGN KEY(activity_id,owner_id) REFERENCES app.study_activity(id,owner_id),
    CONSTRAINT fk_activity_question_result_content FOREIGN KEY(content_id,owner_id) REFERENCES app.learning_content(id,owner_id),
    CONSTRAINT ck_activity_question_result_counts CHECK(question_count > 0 AND correct_count >= 0 AND incorrect_count >= 0 AND question_count=correct_count+incorrect_count)
);
CREATE INDEX ix_activity_question_result_content_date ON app.activity_question_result(owner_id,content_id,recorded_at);
CREATE INDEX ix_activity_question_result_activity_date ON app.activity_question_result(owner_id,activity_id,recorded_at);

CREATE TABLE app.activity_self_assessment (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    activity_id UUID NOT NULL,
    content_id UUID NOT NULL,
    difficulty SMALLINT NOT NULL,
    perceived_performance SMALLINT NOT NULL,
    confidence SMALLINT NOT NULL,
    notes VARCHAR(2000),
    assessed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_activity_self_assessment_activity FOREIGN KEY(activity_id,owner_id) REFERENCES app.study_activity(id,owner_id),
    CONSTRAINT fk_activity_self_assessment_content FOREIGN KEY(content_id,owner_id) REFERENCES app.learning_content(id,owner_id),
    CONSTRAINT ck_activity_self_assessment_scale CHECK(difficulty BETWEEN 1 AND 5 AND perceived_performance BETWEEN 1 AND 5 AND confidence BETWEEN 1 AND 5)
);
CREATE INDEX ix_activity_self_assessment_content_date ON app.activity_self_assessment(owner_id,content_id,assessed_at);
