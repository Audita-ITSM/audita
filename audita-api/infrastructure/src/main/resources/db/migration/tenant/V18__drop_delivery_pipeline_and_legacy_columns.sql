-- V18: Drop delivery-pipeline and legacy columns (deferred destructive migration).
-- This migration is intended for the NEXT release, after V14-V17 have been
-- deployed and verified. It drops the dormant UAT/Deployment tables and the
-- legacy columns that were soft-removed in V14.

-- Drop delivery-pipeline tables (dormant since Sprint 1)
DROP TABLE IF EXISTS request_deployment_comments;
DROP TABLE IF EXISTS request_deployments;
DROP TABLE IF EXISTS request_uat_comments;
DROP TABLE IF EXISTS request_uat_watchers;
DROP TABLE IF EXISTS request_uat_approvers;
DROP TABLE IF EXISTS request_uat;

-- Drop legacy columns soft-removed in V14
ALTER TABLE change_requests DROP COLUMN IF EXISTS approval_type;
ALTER TABLE change_requests DROP COLUMN IF EXISTS approval_locked;
ALTER TABLE change_requests DROP COLUMN IF EXISTS workflow_mode;
ALTER TABLE change_requests DROP COLUMN IF EXISTS sla_deadline;
ALTER TABLE change_requests DROP COLUMN IF EXISTS completion_status;

-- Drop approver ordering column
ALTER TABLE cr_approvers DROP COLUMN IF EXISTS position;
