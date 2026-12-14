ALTER TABLE app.study_plan_item ADD CONSTRAINT uq_study_plan_item_id_owner UNIQUE (id,owner_id);

CREATE TABLE app.study_activity (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    plan_item_id UUID NOT NULL,
    plan_id UUID NOT NULL,
    goal_id UUID,
    contest_id UUID,
    content_id UUID,
    title VARCHAR(240) NOT NULL,
    activity_kind VARCHAR(20) NOT NULL,
    planned_date DATE NOT NULL,
    planned_minutes INTEGER NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PLANNED',
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_study_activity_plan_item UNIQUE(owner_id,plan_item_id),
    CONSTRAINT uq_study_activity_id_owner UNIQUE(id,owner_id),
    CONSTRAINT fk_study_activity_plan_item FOREIGN KEY(plan_item_id,owner_id) REFERENCES app.study_plan_item(id,owner_id),
    CONSTRAINT fk_study_activity_plan FOREIGN KEY(plan_id,owner_id) REFERENCES app.study_plan(id,owner_id),
    CONSTRAINT fk_study_activity_goal FOREIGN KEY(goal_id,owner_id) REFERENCES app.study_goal(id,owner_id),
    CONSTRAINT fk_study_activity_contest FOREIGN KEY(contest_id,owner_id) REFERENCES app.contest(id,owner_id),
    CONSTRAINT fk_study_activity_content FOREIGN KEY(content_id,owner_id) REFERENCES app.learning_content(id,owner_id),
    CONSTRAINT ck_study_activity_kind CHECK(activity_kind IN ('THEORY','QUESTIONS','REVIEW','READING')),
    CONSTRAINT ck_study_activity_minutes CHECK(planned_minutes BETWEEN 25 AND 90),
    CONSTRAINT ck_study_activity_status CHECK(status IN ('PENDING','PLANNED','IN_PROGRESS','COMPLETED','PARTIAL','POSTPONED','CANCELED'))
);
CREATE INDEX ix_study_activity_owner_date ON app.study_activity(owner_id,planned_date,status);

CREATE TABLE app.study_session (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    activity_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    paused_at TIMESTAMPTZ,
    ended_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_study_session_id_owner UNIQUE(id,owner_id),
    CONSTRAINT fk_study_session_activity FOREIGN KEY(activity_id,owner_id) REFERENCES app.study_activity(id,owner_id),
    CONSTRAINT ck_study_session_status CHECK(status IN ('RUNNING','PAUSED','COMPLETED')),
    CONSTRAINT ck_study_session_timestamps CHECK(
      (status='RUNNING' AND paused_at IS NULL AND ended_at IS NULL) OR
      (status='PAUSED' AND paused_at IS NOT NULL AND ended_at IS NULL) OR
      (status='COMPLETED' AND ended_at IS NOT NULL))
);
CREATE UNIQUE INDEX uq_study_session_one_running_per_owner ON app.study_session(owner_id) WHERE status='RUNNING';
CREATE INDEX ix_study_session_activity ON app.study_session(owner_id,activity_id,started_at);

CREATE TABLE app.study_session_segment (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    session_id UUID NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    ended_at TIMESTAMPTZ,
    CONSTRAINT fk_study_session_segment_session FOREIGN KEY(session_id,owner_id) REFERENCES app.study_session(id,owner_id),
    CONSTRAINT ck_study_session_segment_times CHECK(ended_at IS NULL OR ended_at>=started_at)
);
CREATE INDEX ix_study_session_segment_session ON app.study_session_segment(owner_id,session_id,started_at);
