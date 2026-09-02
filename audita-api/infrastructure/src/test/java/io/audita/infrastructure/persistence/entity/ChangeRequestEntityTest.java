package io.audita.infrastructure.persistence.entity;

import io.audita.domain.exception.InvalidStateTransitionException;
import io.audita.domain.model.ApproverStatus;
import io.audita.domain.model.ChangeRequestStatus;
import io.audita.domain.model.CompletionStatus;
import io.audita.domain.model.Priority;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNull;

class ChangeRequestEntityTest {

    @Test
    void submitTransitionsDraftToPendingApproval() {
        ChangeRequestEntity changeRequest = baseChangeRequest();

        changeRequest.submit();

        assertEquals(ChangeRequestStatus.PENDING_APPROVAL, changeRequest.getStatus());
    }

    @Test
    void evaluateApprovalClosureApprovesWhenAllApproversApproved() {
        ChangeRequestEntity changeRequest = baseChangeRequest();
        changeRequest.setStatus(ChangeRequestStatus.PENDING_APPROVAL);

        CrApproverEntity a1 = new CrApproverEntity();
        a1.setStatus(ApproverStatus.APPROVED);
        CrApproverEntity a2 = new CrApproverEntity();
        a2.setStatus(ApproverStatus.APPROVED);

        changeRequest.getApprovers().add(a1);
        changeRequest.getApprovers().add(a2);
        changeRequest.evaluateApprovalClosure(true, false);

        assertEquals(ChangeRequestStatus.APPROVED, changeRequest.getStatus());
    }

    @Test
    void evaluateApprovalClosureRejectsWhenSingleApproverRejected() {
        ChangeRequestEntity changeRequest = baseChangeRequest();
        changeRequest.setStatus(ChangeRequestStatus.PENDING_APPROVAL);

        CrApproverEntity a1 = new CrApproverEntity();
        a1.setStatus(ApproverStatus.REJECTED);
        changeRequest.getApprovers().add(a1);

        changeRequest.evaluateApprovalClosure(true, false);

        assertEquals(ChangeRequestStatus.REJECTED, changeRequest.getStatus());
    }

    @Test
    void evaluateApprovalClosureStaysPendingWhenNotAllApproved() {
        ChangeRequestEntity changeRequest = baseChangeRequest();
        changeRequest.setStatus(ChangeRequestStatus.PENDING_APPROVAL);

        CrApproverEntity a1 = new CrApproverEntity();
        a1.setStatus(ApproverStatus.APPROVED);
        CrApproverEntity a2 = new CrApproverEntity();
        a2.setStatus(ApproverStatus.PENDING);
        changeRequest.getApprovers().add(a1);
        changeRequest.getApprovers().add(a2);

        changeRequest.evaluateApprovalClosure(true, false);

        assertEquals(ChangeRequestStatus.PENDING_APPROVAL, changeRequest.getStatus());
    }

    @Test
    void evaluateApprovalClosureApprovesWhenAllRemainingApproved() {
        ChangeRequestEntity changeRequest = baseChangeRequest();
        changeRequest.setStatus(ChangeRequestStatus.PENDING_APPROVAL);

        CrApproverEntity a1 = new CrApproverEntity();
        a1.setStatus(ApproverStatus.APPROVED);
        changeRequest.getApprovers().add(a1);

        changeRequest.evaluateApprovalClosure(true, false);

        assertEquals(ChangeRequestStatus.APPROVED, changeRequest.getStatus());
        assertEquals(ChangeRequestStatus.APPROVED, changeRequest.getApprovalStatus());
    }

    @Test
    void evaluateApprovalClosureNoOpWhenApproversEmpty() {
        ChangeRequestEntity changeRequest = baseChangeRequest();
        changeRequest.setStatus(ChangeRequestStatus.PENDING_APPROVAL);

        changeRequest.evaluateApprovalClosure(true, false);

        assertEquals(ChangeRequestStatus.PENDING_APPROVAL, changeRequest.getStatus());
    }

    // ── RW15-001: display ID and dual-status fields ────────────────────────────

    @Test
    void displayIdDefaultsToNull() {
        ChangeRequestEntity changeRequest = new ChangeRequestEntity();
        // Migration assumption: display_id is nullable; populated by service layer
        // after insert.
        assertNull(changeRequest.getDisplayId());
    }

    @Test
    void displayIdCanBeSetAndRetrieved() {
        ChangeRequestEntity changeRequest = new ChangeRequestEntity();
        changeRequest.setDisplayId("CR-2026-00042");
        assertEquals("CR-2026-00042", changeRequest.getDisplayId());
    }

    @Test
    void approvalStatusDefaultsToDraft() {
        ChangeRequestEntity changeRequest = new ChangeRequestEntity();
        // Migration assumption: approval_status DEFAULT 'DRAFT' mirrors legacy status
        // column.
        assertEquals(ChangeRequestStatus.DRAFT, changeRequest.getApprovalStatus());
    }

    @Test
    void approvalStatusCanBeSetAndRetrieved() {
        ChangeRequestEntity changeRequest = new ChangeRequestEntity();
        changeRequest.setApprovalStatus(ChangeRequestStatus.PENDING_APPROVAL);
        assertEquals(ChangeRequestStatus.PENDING_APPROVAL, changeRequest.getApprovalStatus());
    }

    // ── RW15-001: dual-status sync ─────────────────────────────────────────────

    @Test
    void submitSyncsApprovalStatus() {
        ChangeRequestEntity changeRequest = baseChangeRequest();

        changeRequest.submit();

        assertEquals(ChangeRequestStatus.PENDING_APPROVAL, changeRequest.getStatus());
        assertEquals(ChangeRequestStatus.PENDING_APPROVAL, changeRequest.getApprovalStatus());
    }

    @Test
    void evaluateApprovalClosureSyncsApprovalStatus() {
        ChangeRequestEntity changeRequest = baseChangeRequest();
        changeRequest.setStatus(ChangeRequestStatus.PENDING_APPROVAL);
        changeRequest.setApprovalStatus(ChangeRequestStatus.PENDING_APPROVAL);

        CrApproverEntity a1 = new CrApproverEntity();
        a1.setStatus(ApproverStatus.APPROVED);
        changeRequest.getApprovers().add(a1);

        changeRequest.evaluateApprovalClosure(true, false);

        assertEquals(ChangeRequestStatus.APPROVED, changeRequest.getStatus());
        assertEquals(ChangeRequestStatus.APPROVED, changeRequest.getApprovalStatus());
    }

    @Test
    void cancelSyncsApprovalStatus() {
        ChangeRequestEntity changeRequest = baseChangeRequest();

        changeRequest.submit();
        changeRequest.cancel();

        assertEquals(ChangeRequestStatus.CANCELLED, changeRequest.getStatus());
        assertEquals(ChangeRequestStatus.CANCELLED, changeRequest.getApprovalStatus());
    }

    // ── completion_status model ────────────────────────────────────────────────

    @Test
    void completionStatusDefaultsToInProgress() {
        ChangeRequestEntity changeRequest = new ChangeRequestEntity();
        assertEquals(CompletionStatus.IN_PROGRESS, changeRequest.getCompletionStatus());
    }

    @Test
    void markCompleteSetsCompletionStatusOnly() {
        ChangeRequestEntity changeRequest = baseChangeRequest();
        changeRequest.submit();
        changeRequest.setStatus(ChangeRequestStatus.APPROVED);
        changeRequest.setApprovalStatus(ChangeRequestStatus.APPROVED);

        changeRequest.markComplete();

        assertEquals(CompletionStatus.COMPLETED, changeRequest.getCompletionStatus());
        assertEquals(ChangeRequestStatus.APPROVED, changeRequest.getStatus());
        assertEquals(ChangeRequestStatus.APPROVED, changeRequest.getApprovalStatus());
    }

    @Test
    void markCompleteRejectsNonApprovedRequest() {
        ChangeRequestEntity changeRequest = baseChangeRequest();

        assertThrows(InvalidStateTransitionException.class, changeRequest::markComplete);
        assertEquals(CompletionStatus.IN_PROGRESS, changeRequest.getCompletionStatus());
    }

    @Test
    void markCompleteIsIdempotentGuarded() {
        ChangeRequestEntity changeRequest = baseChangeRequest();
        changeRequest.setStatus(ChangeRequestStatus.APPROVED);
        changeRequest.setApprovalStatus(ChangeRequestStatus.APPROVED);
        changeRequest.markComplete();

        assertThrows(InvalidStateTransitionException.class, changeRequest::markComplete);
    }

    @Test
    void cancelRejectsCompletedRequest() {
        ChangeRequestEntity changeRequest = baseChangeRequest();
        changeRequest.setStatus(ChangeRequestStatus.APPROVED);
        changeRequest.setApprovalStatus(ChangeRequestStatus.APPROVED);
        changeRequest.markComplete();

        assertThrows(InvalidStateTransitionException.class, changeRequest::cancel);
    }

    // ── RW15-002: department FK fields ──────────────────────────────────────────

    @Test
    void requestDepartmentIdDefaultsToNull() {
        ChangeRequestEntity changeRequest = new ChangeRequestEntity();
        assertNull(changeRequest.getRequestDepartmentId());
    }

    @Test
    void requestDepartmentIdCanBeSetAndRetrieved() {
        ChangeRequestEntity changeRequest = new ChangeRequestEntity();
        UUID deptId = UUID.randomUUID();
        changeRequest.setRequestDepartmentId(deptId);
        assertEquals(deptId, changeRequest.getRequestDepartmentId());
    }

    @Test
    void destinationDepartmentIdDefaultsToNull() {
        ChangeRequestEntity changeRequest = new ChangeRequestEntity();
        assertNull(changeRequest.getDestinationDepartmentId());
    }

    @Test
    void destinationDepartmentIdCanBeSetAndRetrieved() {
        ChangeRequestEntity changeRequest = new ChangeRequestEntity();
        UUID deptId = UUID.randomUUID();
        changeRequest.setDestinationDepartmentId(deptId);
        assertEquals(deptId, changeRequest.getDestinationDepartmentId());
    }

    // ── chk_cr_status persistence invariant (@PrePersist/@PreUpdate) ───────────

    @Test
    void validateStatusInvariantAcceptsAllValidStatuses() {
        for (ChangeRequestStatus valid : ChangeRequestStatus.values()) {
            ChangeRequestEntity changeRequest = new ChangeRequestEntity();
            changeRequest.setStatus(valid);
            changeRequest.setApprovalStatus(valid);
            changeRequest.validateStatusInvariant();
        }
    }

    @Test
    void validateStatusInvariantRejectsNullStatus() {
        ChangeRequestEntity changeRequest = new ChangeRequestEntity();
        changeRequest.setStatus(null);

        assertThrows(InvalidStateTransitionException.class, changeRequest::validateStatusInvariant);
    }

    @Test
    void validateStatusInvariantRejectsNullApprovalStatus() {
        ChangeRequestEntity changeRequest = new ChangeRequestEntity();
        changeRequest.setApprovalStatus(null);

        assertThrows(InvalidStateTransitionException.class, changeRequest::validateStatusInvariant);
    }

    @Test
    void validateStatusInvariantRejectsNullCompletionStatus() {
        ChangeRequestEntity changeRequest = new ChangeRequestEntity();
        changeRequest.setCompletionStatus(null);

        assertThrows(InvalidStateTransitionException.class, changeRequest::validateStatusInvariant);
    }

    private ChangeRequestEntity baseChangeRequest() {
        ChangeRequestEntity changeRequest = new ChangeRequestEntity();
        changeRequest.setTitle("Upgrade core switch firmware");
        changeRequest.setPriority(Priority.HIGH);
        return changeRequest;
    }
}
