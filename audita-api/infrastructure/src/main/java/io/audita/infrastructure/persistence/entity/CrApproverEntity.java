package io.audita.infrastructure.persistence.entity;

import io.audita.domain.model.ApproverStatus;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Table(name = "cr_approvers")
public class CrApproverEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "change_request_id", nullable = false)
    private ChangeRequestEntity changeRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ApproverStatus status = ApproverStatus.PENDING;

    @Column(columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "decision_comment", columnDefinition = "TEXT")
    private String decisionComment;

    private OffsetDateTime decidedAt;

    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now(ZoneOffset.UTC);

    @Column(name = "is_sample", nullable = false)
    private boolean isSample = false;

    protected CrApproverEntity() {
    }

    public CrApproverEntity(ChangeRequestEntity changeRequest, UserEntity user, int position) {
        this.changeRequest = changeRequest;
        this.user = user;
        this.position = position;
    }

    // ── Domain logic ─────────────────────────────────────────────────────────

    public void approve(String comment) {
        this.status = ApproverStatus.APPROVED;
        this.rejectionReason = null;
        this.decisionComment = normalizeComment(comment);
        this.decidedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    public void reject(String reason) {
        this.status = ApproverStatus.REJECTED;
        this.rejectionReason = normalizeComment(reason);
        this.decisionComment = normalizeComment(reason);
        this.decidedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    public void approve() {
        approve(null);
    }

    private String normalizeComment(String comment) {
        return comment == null || comment.isBlank() ? null : comment.trim();
    }

    // ── Accessors ─────────────────────────────────────────────────────────────

    public UUID getId() {
        return id;
    }

    public ChangeRequestEntity getChangeRequest() {
        return changeRequest;
    }

    public void setChangeRequest(ChangeRequestEntity changeRequest) {
        this.changeRequest = changeRequest;
    }

    public UserEntity getUser() {
        return user;
    }

    public void setUser(UserEntity user) {
        this.user = user;
    }

    public int getPosition() {
        return position;
    }

    public void setPosition(int position) {
        this.position = position;
    }

    public ApproverStatus getStatus() {
        return status;
    }

    public void setStatus(ApproverStatus status) {
        this.status = status;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public String getDecisionComment() {
        return decisionComment;
    }

    public void setDecisionComment(String decisionComment) {
        this.decisionComment = decisionComment;
    }

    public OffsetDateTime getDecidedAt() {
        return decidedAt;
    }

    public void setDecidedAt(OffsetDateTime decidedAt) {
        this.decidedAt = decidedAt;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public boolean isSample() {
        return isSample;
    }

    public void setSample(boolean sample) {
        isSample = sample;
    }
}
