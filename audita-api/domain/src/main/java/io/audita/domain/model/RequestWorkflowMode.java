package io.audita.domain.model;

/**
 * @deprecated Removed in PM-style refactor. Kept as a no-op stub for one
 *             release so existing Flyway CHECK constraints continue to compile.
 *             Will be fully deleted in the next release via V18.
 */
@Deprecated(forRemoval = true)
@SuppressWarnings({ "removal", "java:S1123", "java:S1874", "java:S1133" })
public enum RequestWorkflowMode {
    APPROVAL_ONLY,
    DELIVERY_PIPELINE
}
