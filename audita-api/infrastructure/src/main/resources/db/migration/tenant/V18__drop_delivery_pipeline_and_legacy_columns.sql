-- V18: Originally a destructive migration that dropped delivery-pipeline tables
-- and legacy columns. This was intended for the NEXT release but was accidentally
-- included in the active migration folder.
--
-- V18 has been converted to a NO-OP because the entity layer still references
-- these columns (kept dormant for one release per the PM-style refactor blueprint).
-- V19 restores any columns that V18 dropped before it was converted to a no-op.
--
-- The actual destructive migration lives at:
--   db/migration/deferred/V18__drop_delivery_pipeline_and_legacy_columns.sql
-- and should be activated in the next release after the entity references are removed.

SELECT 1;