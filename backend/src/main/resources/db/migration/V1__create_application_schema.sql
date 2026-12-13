-- Establish the application-owned schema boundary.
-- Business tables will be introduced by feature-specific migrations.
COMMENT ON SCHEMA app IS 'AprovaTrack application schema';
