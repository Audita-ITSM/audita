-- V16: Add group-level participation tables.
-- Groups can be approvers or watchers on a change request, resolved at query time
-- through group membership (no snapshot expansion into individual rows).

CREATE TABLE IF NOT EXISTS cr_approver_groups (
    id UUID PRIMARY KEY,
    change_request_id UUID NOT NULL REFERENCES change_requests(id) ON DELETE CASCADE,
    group_id UUID NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
    is_sample BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_cr_approver_group UNIQUE (change_request_id, group_id)
);

CREATE TABLE IF NOT EXISTS cr_watcher_groups (
    id UUID PRIMARY KEY,
    change_request_id UUID NOT NULL REFERENCES change_requests(id) ON DELETE CASCADE,
    group_id UUID NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
    is_sample BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_cr_watcher_group UNIQUE (change_request_id, group_id)
);

CREATE INDEX IF NOT EXISTS idx_cr_approver_groups_cr ON cr_approver_groups(change_request_id);
CREATE INDEX IF NOT EXISTS idx_cr_approver_groups_group ON cr_approver_groups(group_id);
CREATE INDEX IF NOT EXISTS idx_cr_watcher_groups_cr ON cr_watcher_groups(change_request_id);
CREATE INDEX IF NOT EXISTS idx_cr_watcher_groups_group ON cr_watcher_groups(group_id);