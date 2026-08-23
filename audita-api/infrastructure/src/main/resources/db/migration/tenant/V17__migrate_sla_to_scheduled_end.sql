-- V17: Migrate SLA to scheduled_end and drop risk_level/category columns.
-- scheduledEnd becomes the SLA deadline. Copy legacy sla_deadline into scheduled_end
-- where scheduled_end is null, then drop risk_level and category columns.

UPDATE change_requests
SET scheduled_end = sla_deadline
WHERE scheduled_end IS NULL
  AND sla_deadline IS NOT NULL;

ALTER TABLE change_requests DROP COLUMN IF EXISTS risk_level;
ALTER TABLE change_requests DROP COLUMN IF EXISTS category;