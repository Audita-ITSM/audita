ALTER TABLE cr_approvers
    ADD COLUMN IF NOT EXISTS decision_comment TEXT;
