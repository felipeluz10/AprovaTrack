ALTER TABLE app.study_session ADD COLUMN last_heartbeat_at TIMESTAMPTZ;
UPDATE app.study_session SET last_heartbeat_at=started_at WHERE status='RUNNING';
ALTER TABLE app.study_session ALTER COLUMN last_heartbeat_at SET DEFAULT now();
ALTER TABLE app.study_session ADD CONSTRAINT ck_study_session_heartbeat
  CHECK (last_heartbeat_at IS NULL OR last_heartbeat_at >= started_at);
