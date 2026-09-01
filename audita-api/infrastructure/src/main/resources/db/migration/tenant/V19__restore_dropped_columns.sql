-- V19: Restore columns dropped prematurely by V18.
-- V18 was intended for the NEXT release but was accidentally included in the
-- active migration folder. The entity layer still references these columns
-- (kept dormant for one release per the PM-style refactor blueprint).
-- This migration re-adds them so the schema matches the entity mappings.
--
-- sonar: NOSONAR — DDL string literals like 'PENDING' are intentionally repeated
-- per-column for clarity; extracting to a SQL variable would reduce readability.

-- Restore legacy columns on change_requests
ALTER TABLE change_requests ADD COLUMN IF NOT EXISTS approval_type VARCHAR(32);
ALTER TABLE change_requests ADD COLUMN IF NOT EXISTS approval_locked BOOLEAN DEFAULT FALSE;
ALTER TABLE change_requests ADD COLUMN IF NOT EXISTS workflow_mode VARCHAR(32) DEFAULT 'APPROVAL_ONLY';
ALTER TABLE change_requests ADD COLUMN IF NOT EXISTS sla_deadline TIMESTAMPTZ;
ALTER TABLE change_requests ADD COLUMN IF NOT EXISTS completion_status VARCHAR(32) NOT NULL DEFAULT 'IN_PROGRESS';

-- Restore approver ordering column
ALTER TABLE cr_approvers ADD COLUMN IF NOT EXISTS position INT;

-- Restore delivery-pipeline tables (dormant — entity classes still reference them)
CREATE TABLE IF NOT EXISTS request_uat (
    id UUID PRIMARY KEY,
    request_id UUID NOT NULL REFERENCES change_requests(id) ON DELETE CASCADE,
    title VARCHAR(500),
    details TEXT,
    status VARCHAR(50) DEFAULT 'PENDING', -- NOSONAR — DDL default
    read_only BOOLEAN DEFAULT FALSE,
    requester_signed_off BOOLEAN DEFAULT FALSE,
    created_by UUID,
    started_by UUID,
    started_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS request_uat_approvers (
    id UUID PRIMARY KEY,
    uat_id UUID NOT NULL REFERENCES request_uat(id) ON DELETE CASCADE,
    user_id UUID NOT NULL,
    position INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING', -- NOSONAR — DDL default
    rejection_reason TEXT,
    decision_comment TEXT,
    decided_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS request_uat_watchers (
    id UUID PRIMARY KEY,
    uat_id UUID NOT NULL REFERENCES request_uat(id) ON DELETE CASCADE,
    user_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS request_uat_comments (
    id UUID PRIMARY KEY,
    uat_id UUID NOT NULL REFERENCES request_uat(id) ON DELETE CASCADE,
    author_id UUID NOT NULL,
    body TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS request_deployments (
    id UUID PRIMARY KEY,
    request_id UUID NOT NULL REFERENCES change_requests(id) ON DELETE CASCADE,
    uat_id UUID,
    assignee_id UUID,
    status VARCHAR(50) DEFAULT 'PENDING', -- NOSONAR — DDL default
    created_by UUID,
    promoted_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS request_deployment_comments (
    id UUID PRIMARY KEY,
    deployment_id UUID NOT NULL REFERENCES request_deployments(id) ON DELETE CASCADE,
    author_id UUID NOT NULL,
    body TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);