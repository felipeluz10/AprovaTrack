CREATE TABLE app.study_goal (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    parent_goal_id UUID,
    contest_id UUID,
    discipline_id UUID,
    content_id UUID,
    title VARCHAR(180) NOT NULL,
    description VARCHAR(2000),
    goal_type VARCHAR(20) NOT NULL,
    period_type VARCHAR(20) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    target_value NUMERIC(12,2) NOT NULL,
    unit VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    archived_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_study_goal_id_owner UNIQUE (id,owner_id),
    CONSTRAINT fk_study_goal_owner FOREIGN KEY (owner_id) REFERENCES app.user_account(id),
    CONSTRAINT fk_study_goal_parent FOREIGN KEY (parent_goal_id,owner_id) REFERENCES app.study_goal(id,owner_id),
    CONSTRAINT fk_study_goal_contest FOREIGN KEY (contest_id,owner_id) REFERENCES app.contest(id,owner_id),
    CONSTRAINT fk_study_goal_discipline FOREIGN KEY (discipline_id,owner_id) REFERENCES app.discipline(id,owner_id),
    CONSTRAINT fk_study_goal_content FOREIGN KEY (content_id,owner_id) REFERENCES app.learning_content(id,owner_id),
    CONSTRAINT ck_study_goal_type CHECK (goal_type IN ('TIME','CONTENT','ACTIVITY','PERFORMANCE')),
    CONSTRAINT ck_study_goal_period CHECK (period_type IN ('DAILY','WEEKLY','CUSTOM')),
    CONSTRAINT ck_study_goal_dates CHECK (start_date <= end_date),
    CONSTRAINT ck_study_goal_target CHECK (target_value > 0),
    CONSTRAINT ck_study_goal_status CHECK (status IN ('ACTIVE','PAUSED','COMPLETED','CANCELED')),
    CONSTRAINT ck_study_goal_unit CHECK (
      (goal_type='TIME' AND unit='MINUTES') OR
      (goal_type='CONTENT' AND unit='ITEMS') OR
      (goal_type='ACTIVITY' AND unit='ACTIVITIES') OR
      (goal_type='PERFORMANCE' AND unit='PERCENT')
    )
);
CREATE INDEX ix_study_goal_owner_period ON app.study_goal(owner_id,start_date,end_date,status);
CREATE INDEX ix_study_goal_parent ON app.study_goal(owner_id,parent_goal_id);

CREATE TABLE app.study_goal_progress (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    goal_id UUID NOT NULL,
    measured_at TIMESTAMPTZ NOT NULL,
    measured_value NUMERIC(12,2) NOT NULL,
    note VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_study_goal_progress_goal FOREIGN KEY (goal_id,owner_id) REFERENCES app.study_goal(id,owner_id),
    CONSTRAINT ck_study_goal_progress_value CHECK (measured_value > 0),
    CONSTRAINT uq_study_goal_progress_id_owner UNIQUE (id,owner_id)
);
CREATE INDEX ix_study_goal_progress_history ON app.study_goal_progress(owner_id,goal_id,measured_at);
