package io.audita.infrastructure.persistence.entity;

import io.audita.domain.model.ChangeRequestStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ChangeRequestApprovalClosureTest {

    @Test
    void mixedApprovalAndRejectionRemainsPending() {
        ChangeRequestEntity request = requestWithApprovers(2);
        request.getApprovers().get(0).approve();
        request.getApprovers().get(1).reject("Needs more detail");

        request.evaluateApprovalClosure(true, false);

        assertThat(request.getStatus()).isEqualTo(ChangeRequestStatus.PENDING_APPROVAL);
        assertThat(request.getApprovalStatus()).isEqualTo(ChangeRequestStatus.PENDING_APPROVAL);
    }

    @Test
    void unanimousRejectionClosesRequestAsRejected() {
        ChangeRequestEntity request = requestWithApprovers(2);
        request.getApprovers().forEach(approver -> approver.reject("Rejected"));

        request.evaluateApprovalClosure(true, false);

        assertThat(request.getStatus()).isEqualTo(ChangeRequestStatus.REJECTED);
        assertThat(request.getApprovalStatus()).isEqualTo(ChangeRequestStatus.REJECTED);
    }

    @Test
    void allApprovalsCloseRequestAsApproved() {
        ChangeRequestEntity request = requestWithApprovers(2);
        request.getApprovers().forEach(CrApproverEntity::approve);

        request.evaluateApprovalClosure(true, false);

        assertThat(request.getStatus()).isEqualTo(ChangeRequestStatus.APPROVED);
        assertThat(request.getApprovalStatus()).isEqualTo(ChangeRequestStatus.APPROVED);
    }

    private ChangeRequestEntity requestWithApprovers(int count) {
        ChangeRequestEntity request = new ChangeRequestEntity();
        request.setStatus(ChangeRequestStatus.PENDING_APPROVAL);
        request.setApprovalStatus(ChangeRequestStatus.PENDING_APPROVAL);
        for (int index = 1; index <= count; index++) {
            UserEntity user = new UserEntity("approver" + index + "@example.com", "Approver " + index);
            request.getApprovers().add(new CrApproverEntity(request, user, index));
        }
        return request;
    }
}
