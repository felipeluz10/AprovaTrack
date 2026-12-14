CREATE TABLE app.professional_goal (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    title VARCHAR(180) NOT NULL,
    area VARCHAR(80),
    description VARCHAR(2000),
    priority SMALLINT NOT NULL DEFAULT 3,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    target_date DATE,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    archived_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_professional_goal_id_owner UNIQUE (id,owner_id),
    CONSTRAINT fk_professional_goal_owner FOREIGN KEY (owner_id) REFERENCES app.user_account(id),
    CONSTRAINT ck_professional_goal_priority CHECK (priority BETWEEN 1 AND 5),
    CONSTRAINT ck_professional_goal_status CHECK (status IN ('ACTIVE','PAUSED','COMPLETED'))
);
CREATE UNIQUE INDEX uq_professional_goal_primary ON app.professional_goal(owner_id)
    WHERE is_primary=TRUE AND archived_at IS NULL AND status='ACTIVE';
CREATE INDEX ix_professional_goal_owner_status ON app.professional_goal(owner_id,status,priority);

CREATE TABLE app.study_availability_setting (
    owner_id UUID PRIMARY KEY REFERENCES app.user_account(id),
    availability_type VARCHAR(20) NOT NULL DEFAULT 'HYBRID',
    weekly_max_minutes INTEGER NOT NULL DEFAULT 0,
    daily_target_minutes INTEGER NOT NULL DEFAULT 0,
    daily_max_minutes INTEGER NOT NULL DEFAULT 0,
    buffer_percent SMALLINT NOT NULL DEFAULT 15,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_availability_type CHECK (availability_type IN ('FIXED','FLEXIBLE','HYBRID')),
    CONSTRAINT ck_availability_weekly CHECK (weekly_max_minutes BETWEEN 0 AND 10080),
    CONSTRAINT ck_availability_daily_target CHECK (daily_target_minutes BETWEEN 0 AND 1440),
    CONSTRAINT ck_availability_daily_max CHECK (daily_max_minutes BETWEEN 0 AND 1440),
    CONSTRAINT ck_availability_target_max CHECK (daily_target_minutes <= daily_max_minutes),
    CONSTRAINT ck_availability_buffer CHECK (buffer_percent BETWEEN 10 AND 20)
);

CREATE TABLE app.availability_window (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES app.user_account(id),
    day_of_week SMALLINT NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    preference VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_availability_day CHECK (day_of_week BETWEEN 1 AND 7),
    CONSTRAINT ck_availability_time CHECK (start_time < end_time),
    CONSTRAINT ck_availability_preference CHECK (preference IN ('PREFERRED','POSSIBLE','PROHIBITED')),
    CONSTRAINT uq_availability_window_id_owner UNIQUE (id,owner_id)
);
CREATE INDEX ix_availability_window_day ON app.availability_window(owner_id,day_of_week,start_time);

CREATE TABLE app.availability_rest_day (
    owner_id UUID NOT NULL REFERENCES app.user_account(id),
    day_of_week SMALLINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (owner_id,day_of_week),
    CONSTRAINT ck_availability_rest_day CHECK (day_of_week BETWEEN 1 AND 7)
);

CREATE TABLE app.availability_exception (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES app.user_account(id),
    exception_date DATE NOT NULL,
    exception_type VARCHAR(20) NOT NULL,
    start_time TIME,
    end_time TIME,
    note VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_availability_exception_type CHECK (exception_type IN ('UNAVAILABLE','ADDITIONAL')),
    CONSTRAINT ck_availability_exception_time CHECK (
      (start_time IS NULL AND end_time IS NULL) OR
      (start_time IS NOT NULL AND end_time IS NOT NULL AND start_time < end_time)
    ),
    CONSTRAINT ck_availability_exception_additional CHECK (
      exception_type <> 'ADDITIONAL' OR (start_time IS NOT NULL AND end_time IS NOT NULL)
    ),
    CONSTRAINT uq_availability_exception_id_owner UNIQUE (id,owner_id)
);
CREATE INDEX ix_availability_exception_date ON app.availability_exception(owner_id,exception_date);
