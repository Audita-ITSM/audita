package io.audita.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * Stores a group as a watcher on a change request.
 * All members of the group can see the request, comment, and upload
 * attachments.
 */
@Entity
@Table(name = "cr_watcher_groups", uniqueConstraints = @UniqueConstraint(columnNames = { "change_request_id",
        "group_id" }))
public class CrWatcherGroupEntity {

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

    protected CrWatcherGroupEntity() {
    }

    public CrWatcherGroupEntity(ChangeRequestEntity changeRequest, GroupEntity group) {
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