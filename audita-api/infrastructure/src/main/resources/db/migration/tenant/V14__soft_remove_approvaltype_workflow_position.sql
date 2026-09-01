-- V14: Soft-remove ApprovalType, workflow mode, and approver ordering.
-- These columns are kept (nullable) for one release to allow safe rollback.
-- They will be fully dropped in the next release via V18.

-- 1. Make approval_type nullable (was NOT NULL with CHECK constraint)
ALTER TABLE change_requests ALTER COLUMN approval_type DROP NOT NULL;

-- 2. Drop the CHECK constraint on approval_type (if it exists)
ALTER TABLE change_requests DROP CONSTRAINT IF EXISTS chk_cr_approval;

-- 3. Make approval_locked nullable (was NOT NULL DEFAULT false)
ALTER TABLE change_requests ALTER COLUMN approval_locked DROP NOT NULL;

-- 4. Make workflow_mode nullable (was NOT NULL DEFAULT 'APPROVAL_ONLY')
ALTER TABLE change_requests ALTER COLUMN workflow_mode DROP NOT NULL;

-- 5. Drop the CHECK constraint on workflow_mode (if it exists)
ALTER TABLE change_requests DROP CONSTRAINT IF EXISTS chk_workflow_mode;

-- 6. Make position nullable on cr_approvers (was NOT NULL)
ALTER TABLE cr_approvers ALTER COLUMN position DROP NOT NULL;

-- 7. Make risk_level nullable (was NOT NULL)
ALTER TABLE change_requests ALTER COLUMN risk_level DROP NOT NULL;

-- 8. Make completion_status nullable (was NOT NULL DEFAULT 'IN_PROGRESS')
ALTER TABLE change_requests ALTER COLUMN completion_status DROP NOT NULL;

-- Note: The UAT/Deployment tables (request_uat, request_uat_approvers,
-- request_uat_watchers, request_uat_comments, request_deployments,
-- request_deployment_comments) are intentionally left in place.
-- They will be dropped in V18__drop_delivery_pipeline_and_legacy_columns.sql.