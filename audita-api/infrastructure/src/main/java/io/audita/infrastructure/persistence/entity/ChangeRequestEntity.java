package io.audita.infrastructure.persistence.entity;

import io.audita.domain.exception.InvalidStateTransitionException;
import io.audita.domain.model.*;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "change_requests")
public class ChangeRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ChangeRequestStatus status = ChangeRequestStatus.DRAFT;

    private OffsetDateTime scheduledStart;
    private OffsetDateTime scheduledEnd;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "TEXT[]")
    private String[] affectedSystems = new String[0];

    @Column(nullable = false)
    private boolean slaBreached = false;

    @Column(name = "is_sample", nullable = false)
    private boolean isSample = false;

    @Column(name = "display_id")
    private String displayId;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false)
    private ChangeRequestStatus approvalStatus = ChangeRequestStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "completion_status", nullable = false)
    private CompletionStatus completionStatus = CompletionStatus.IN_PROGRESS;

    @Column(name = "request_department_id")
    private UUID requestDepartmentId;

    @Column(name = "destination_department_id")
    private UUID destinationDepartmentId;

    @Column(name = "request_group_id")
    private UUID requestGroupId;

    @Column(name = "destination_group_id")
    private UUID destinationGroupId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private UserEntity createdBy;

    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now(ZoneOffset.UTC);

    @Column(nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now(ZoneOffset.UTC);

    @OneToMany(mappedBy = "changeRequest", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<CrApproverEntity> approvers = new ArrayList<>();

    public ChangeRequestEntity() {
        // Required by JPA — do not remove.
    }

    /**
     * Single {@code @PreUpdate} callback for this entity: refreshes the
     * updatedAt timestamp and validates the persisted status against
     * chk_cr_status (see V1__create_tenant_schema.sql) before insert/update,
     * surfacing an invalid lifecycle state as a domain error instead of a SQL
     * constraint violation (SQLState 23514) at flush time.
     * <p>
     * JPA permits at most one callback method per lifecycle event per entity
     * class, so timestamp refresh and validation must share this method.
     */
    @PrePersist
    @PreUpdate
    public void validateStatusInvariant() {
        this.updatedAt = OffsetDateTime.now(ZoneOffset.UTC);

        if (status == null || approvalStatus == null || completionStatus == null) {
            throw new InvalidStateTransitionException(
                    "Change request lifecycle fields must not be null.");
        }
        boolean validStatus = status == ChangeRequestStatus.DRAFT
                || status == ChangeRequestStatus.PENDING_APPROVAL
                || status == ChangeRequestStatus.APPROVED
                || status == ChangeRequestStatus.REJECTED
                || status == ChangeRequestStatus.CANCELLED;
        if (!validStatus) {
            throw new InvalidStateTransitionException(
                    "Status " + status + " is not a valid change request status.");
        }
    }

    // ── Domain logic ─────────────────────────────────────────────────────────

    public void submit() {
        if (this.status != ChangeRequestStatus.DRAFT) {
            throw new InvalidStateTransitionException(
                    "Only DRAFT change requests can be submitted. Current status: " + this.status);
        }
        this.status = ChangeRequestStatus.PENDING_APPROVAL;
        this.approvalStatus = ChangeRequestStatus.PENDING_APPROVAL;
    }

    public void cancel() {
        if (this.completionStatus == CompletionStatus.COMPLETED || this.status.isClosed()) {
            throw new InvalidStateTransitionException(
                    "Cannot cancel a closed change request. Current status: " + this.status);
        }
        this.status = ChangeRequestStatus.CANCELLED;
        this.approvalStatus = ChangeRequestStatus.CANCELLED;
    }

    /**
     * Marks this request as delivered. Only an APPROVED request can be
     * completed; completion is tracked on the dedicated completion_status
     * column so the approval lifecycle remains untouched.
     */
    public void markComplete() {
        if (this.completionStatus == CompletionStatus.COMPLETED) {
            throw new InvalidStateTransitionException(
                    "Change request is already completed.");
        }
        if (this.status != ChangeRequestStatus.APPROVED) {
            throw new InvalidStateTransitionException(
                    "Only APPROVED change requests can be completed. Current status: " + this.status);
        }
        this.completionStatus = CompletionStatus.COMPLETED;
    }

    public void markSlaBreached() {
        this.slaBreached = true;
    }

    /**
     * Re-evaluates and applies closure state after every approver decision.
     * For direct approvers: all must approve for APPROVED, any rejection for
     * REJECTED.
     * For group approvers: at least one member per group must approve.
     *
     * @param allGroupsApproved true if every approver group has at least one member
     *                          who approved;
     *                          also true if there are no approver-groups
     * @param anyGroupRejected  true if any approver group member rejected
     */
    public void evaluateApprovalClosure(boolean allGroupsApproved, boolean anyGroupRejected) {
        if (this.status != ChangeRequestStatus.PENDING_APPROVAL) {
            return;
        }
        if (approvers == null || approvers.isEmpty()) {
            return;
        }
        int approvedCount = 0;
        int rejectedCount = 0;
        for (CrApproverEntity approver : approvers) {
            if (approver.getStatus() == ApproverStatus.REJECTED) {
                rejectedCount++;
            }
            if (approver.getStatus() == ApproverStatus.APPROVED) {
                approvedCount++;
            }
        }
        boolean allDirectApproved = approvedCount == approvers.size();
        boolean allDirectRejected = rejectedCount == approvers.size() ||
                (approvers.size() == 1 && rejectedCount == 1);

        if (allDirectApproved && allGroupsApproved) {
            this.status = ChangeRequestStatus.APPROVED;
            this.approvalStatus = ChangeRequestStatus.APPROVED;
        } else if (allDirectRejected || anyGroupRejected) {
            this.status = ChangeRequestStatus.REJECTED;
            this.approvalStatus = ChangeRequestStatus.REJECTED;
        }
    }

    // ── Accessors ─────────────────────────────────────────────────────────────

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }

    public ChangeRequestStatus getStatus() {
        return status;
    }

    public void setStatus(ChangeRequestStatus status) {
        this.status = status;
    }

    public OffsetDateTime getScheduledStart() {
        return scheduledStart;
    }

    public void setScheduledStart(OffsetDateTime scheduledStart) {
        this.scheduledStart = scheduledStart;
    }

    public OffsetDateTime getScheduledEnd() {
        return scheduledEnd;
    }

    public void setScheduledEnd(OffsetDateTime scheduledEnd) {
        this.scheduledEnd = scheduledEnd;
    }

    public String[] getAffectedSystems() {
        return affectedSystems;
    }

    public void setAffectedSystems(String[] affectedSystems) {
        this.affectedSystems = affectedSystems;
    }

    public boolean isSlaBreached() {
        return slaBreached;
    }

    public void setSlaBreached(boolean slaBreached) {
        this.slaBreached = slaBreached;
    }

    public UserEntity getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(UserEntity createdBy) {
        this.createdBy = createdBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public List<CrApproverEntity> getApprovers() {
        return approvers;
    }

    public boolean isSample() {
        return isSample;
    }

    public void setSample(boolean sample) {
        isSample = sample;
    }

    public String getDisplayId() {
        return displayId;
    }

    public void setDisplayId(String displayId) {
        this.displayId = displayId;
    }

    public ChangeRequestStatus getApprovalStatus() {
        return approvalStatus;
    }

    public void setApprovalStatus(ChangeRequestStatus approvalStatus) {
        this.approvalStatus = approvalStatus;
    }

    public CompletionStatus getCompletionStatus() {
        return completionStatus;
    }

    public void setCompletionStatus(CompletionStatus completionStatus) {
        this.completionStatus = completionStatus;
    }

    public UUID getRequestDepartmentId() {
        return requestDepartmentId;
    }

    public void setRequestDepartmentId(UUID requestDepartmentId) {
        this.requestDepartmentId = requestDepartmentId;
    }

    public UUID getDestinationDepartmentId() {
        return destinationDepartmentId;
    }

    public void setDestinationDepartmentId(UUID destinationDepartmentId) {
        this.destinationDepartmentId = destinationDepartmentId;
    }

    public UUID getRequestGroupId() {
        return requestGroupId;
    }

    public void setRequestGroupId(UUID requestGroupId) {
        this.requestGroupId = requestGroupId;
    }

    public UUID getDestinationGroupId() {
        return destinationGroupId;
    }

    public void setDestinationGroupId(UUID destinationGroupId) {
        this.destinationGroupId = destinationGroupId;
    }
}
