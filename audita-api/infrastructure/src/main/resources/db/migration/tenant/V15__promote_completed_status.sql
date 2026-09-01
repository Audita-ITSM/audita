-- V15: Promote COMPLETED to a top-level ChangeRequestStatus.
-- Migrates rows where completion_status = 'COMPLETED' and status = 'APPROVED'
-- to status = 'COMPLETED'. The completion_status column is kept (dormant) for
-- one release and will be dropped in V18.

UPDATE change_requests
SET status = 'COMPLETED'
WHERE completion_status = 'COMPLETED'
  AND status = 'APPROVED';