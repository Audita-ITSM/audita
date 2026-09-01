package io.audita.domain.model;

/**
 * Approval lifecycle of a change request. Delivery/completion progress is
 * tracked separately by {@link CompletionStatus} on the completion_status
 * column, mirroring the chk_cr_status / chk_approval_status database
 * constraints (which do not allow a COMPLETED approval state).
 */
public enum ChangeRequestStatus {
    DRAFT,
    PENDING_APPROVAL,
    APPROVED,
    REJECTED,
    CANCELLED;

    public boolean isClosed() {
        return this == APPROVED || this == REJECTED || this == CANCELLED;
    }

    public boolean isEditable() {
        return this == DRAFT || this == PENDING_APPROVAL;
    }
}
