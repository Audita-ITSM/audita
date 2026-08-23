package io.audita.domain.model;

/**
 * @deprecated Removed in PM-style refactor. Kept as a no-op stub for one
 *             release so existing Flyway CHECK constraints continue to compile.
 *             Will be fully deleted in the next release via V18.
 */
@Deprecated(forRemoval = true)
@SuppressWarnings("removal")
public enum RequestWorkflowMode {
    APPROVAL_ONLY,
    DELIVERY_PIPELINE
}
