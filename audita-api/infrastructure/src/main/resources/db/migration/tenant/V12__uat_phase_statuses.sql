-- V12: Support finalized independent QA phase states.
ALTER TABLE request_uat
    DROP CONSTRAINT IF EXISTS chk_uat_status;

ALTER TABLE request_uat
    ADD CONSTRAINT chk_uat_status
    CHECK (status IN ('NOT_STARTED', 'IN_PROGRESS', 'PASSED', 'FAILED', 'APPROVED', 'REJECTED', 'PROMOTED'));

ALTER TABLE request_uat
    ADD COLUMN IF NOT EXISTS started_by UUID REFERENCES users(id),
    ADD COLUMN IF NOT EXISTS started_at TIMESTAMPTZ;
