package io.audita.infrastructure.persistence.repository;

import io.audita.domain.model.ChangeRequestStatus;
import io.audita.domain.model.Priority;
import io.audita.infrastructure.persistence.entity.ChangeRequestEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface ChangeRequestRepository extends JpaRepository<ChangeRequestEntity, UUID> {

       long deleteByIsSampleTrue();

       long countByIsSampleTrue();

       @Query("SELECT cr FROM ChangeRequestEntity cr " +
                     "WHERE (:status IS NULL OR cr.status = :status) " +
                     "AND (:priority IS NULL OR cr.priority = :priority) " +
                     "AND (:category IS NULL OR LOWER(cr.category) = LOWER(CAST(:category AS String))) " +
                     "AND (:createdById IS NULL OR cr.createdBy.id = :createdById) " +
                     // Draft CRs are private — only the creator can see their own drafts.
                     "AND (cr.status <> :draftStatus OR cr.createdBy.id = :viewerId) " +
                     // Admin/Auditor/Super Admin can view all. Other users can only view own CRs,
                     // CRs where they are direct approvers/watchers, or CRs where they are members
                     // of an approver/watcher group.
                     "AND (:viewerHasGlobalAccess = TRUE OR cr.createdBy.id = :viewerId OR EXISTS (" +
                     "  SELECT 1 FROM CrApproverEntity ca WHERE ca.changeRequest = cr AND ca.user.id = :viewerId" +
                     ") OR EXISTS (" +
                     "  SELECT 1 FROM CrWatcherEntity cw WHERE cw.changeRequest = cr AND cw.user.id = :viewerId" +
                     ") OR EXISTS (" +
                     "  SELECT 1 FROM CrApproverGroupEntity ag " +
                     "  WHERE ag.changeRequest = cr AND ag.group.id IN " +
                     "    (SELECT gm.group.id FROM GroupMemberEntity gm WHERE gm.user.id = :viewerId)" +
                     ") OR EXISTS (" +
                     "  SELECT 1 FROM CrWatcherGroupEntity wg " +
                     "  WHERE wg.changeRequest = cr AND wg.group.id IN " +
                     "    (SELECT gm.group.id FROM GroupMemberEntity gm WHERE gm.user.id = :viewerId)" +
                     "))")
       Page<ChangeRequestEntity> findAllFiltered(
                     @Param("status") ChangeRequestStatus status,
                     @Param("priority") Priority priority,
                     @Param("category") String category,
                     @Param("createdById") UUID createdById,
                     @Param("viewerId") UUID viewerId,
                     @Param("viewerHasGlobalAccess") boolean viewerHasGlobalAccess,
                     @Param("draftStatus") ChangeRequestStatus draftStatus,
                     Pageable pageable);

       Page<ChangeRequestEntity> findByStatus(ChangeRequestStatus status, Pageable pageable);

       long countByStatus(ChangeRequestStatus status);

       long countByStatusInAndSlaBreachedTrue(List<ChangeRequestStatus> statuses);

       Page<ChangeRequestEntity> findByCreatedById(UUID userId, Pageable pageable);

       @Query("SELECT DISTINCT cr.category FROM ChangeRequestEntity cr WHERE cr.category IS NOT NULL AND cr.category <> ''")
       List<String> findDistinctCategories();

       // CRs pending SLA breach evaluation: deadline passed and not yet flagged
       @Query("SELECT cr FROM ChangeRequestEntity cr WHERE cr.slaDeadline IS NOT NULL " +
                     "AND cr.slaDeadline < :now AND cr.slaBreached = FALSE " +
                     "AND cr.status = 'PENDING_APPROVAL'")
       List<ChangeRequestEntity> findSlaBreached(@Param("now") OffsetDateTime now);

       // CRs approaching SLA warning threshold
       @Query("SELECT cr FROM ChangeRequestEntity cr WHERE cr.slaDeadline IS NOT NULL " +
                     "AND cr.slaDeadline BETWEEN :now AND :warningAt " +
                     "AND cr.slaBreached = FALSE AND cr.status = 'PENDING_APPROVAL'")
       List<ChangeRequestEntity> findSlaWarning(
                     @Param("now") OffsetDateTime now,
                     @Param("warningAt") OffsetDateTime warningAt);

       @Query("SELECT cr FROM ChangeRequestEntity cr WHERE " +
                     "LOWER(cr.displayId) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
                     "LOWER(cr.title) LIKE LOWER(CONCAT('%', :query, '%'))")
       List<ChangeRequestEntity> searchByDisplayIdOrTitle(@Param("query") String query, Pageable pageable);
}
