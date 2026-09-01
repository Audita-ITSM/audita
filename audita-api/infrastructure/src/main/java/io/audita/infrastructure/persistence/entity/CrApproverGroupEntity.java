package io.audita.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * Stores a group as an approver on a change request.
 * The group is considered "approved" when any one of its members approves.
 * Non-approving members of an approver group get implicit watcher access.
 */
@Entity
@Table(name = "cr_approver_groups", uniqueConstraints = @UniqueConstraint(columnNames = { "change_request_id",
        "group_id" }))
public class CrApproverGroupEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "change_request_id", nullable = false)
    private ChangeRequestEntity changeRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private GroupEntity group;

    @Column(name = "is_sample", nullable = false)
    private boolean isSample = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now(ZoneOffset.UTC);

    protected CrApproverGroupEntity() {
    }

    public CrApproverGroupEntity(ChangeRequestEntity changeRequest, GroupEntity group) {
        this.changeRequest = changeRequest;
        this.group = group;
    }

    public UUID getId() {
        return id;
    }

    public ChangeRequestEntity getChangeRequest() {
        return changeRequest;
    }

    public GroupEntity getGroup() {
        return group;
    }

    public boolean isSample() {
        return isSample;
    }

    public void setSample(boolean sample) {
        this.isSample = sample;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}