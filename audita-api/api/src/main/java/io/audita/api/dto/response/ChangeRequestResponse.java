package io.audita.api.dto.response;

import io.audita.domain.model.ChangeRequestStatus;
import io.audita.domain.model.CompletionStatus;
import io.audita.domain.model.Priority;
import io.audita.infrastructure.persistence.entity.ChangeRequestEntity;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public record ChangeRequestResponse(
                UUID id,
                String title,
                String description,
                Priority priority,
                ChangeRequestStatus status,
                OffsetDateTime scheduledStart,
                OffsetDateTime scheduledEnd,
                List<String> affectedSystems,
                OffsetDateTime slaDeadline,
                boolean slaBreached,
                UUID createdBy,
                String createdByEmail,
                String createdByFullName,
                OffsetDateTime createdAt,
                OffsetDateTime updatedAt,
                String displayId,
                ChangeRequestStatus approvalStatus,
                CompletionStatus completionStatus,
                UUID requestDepartmentId,
                UUID destinationDepartmentId,
                UUID requestGroupId,
                UUID destinationGroupId,
                List<CrWatcherResponse> watchers) {
        public static ChangeRequestResponse from(ChangeRequestEntity entity) {
                return from(entity, List.of());
        }

        public static ChangeRequestResponse from(ChangeRequestEntity entity, List<CrWatcherResponse> watchers) {
                UUID createdById = entity.getCreatedBy() != null ? entity.getCreatedBy().getId() : null;
                String createdByEmail = entity.getCreatedBy() != null ? entity.getCreatedBy().getEmail() : null;
                String createdByFullName = entity.getCreatedBy() != null ? entity.getCreatedBy().getFullName() : null;
                List<String> systems = entity.getAffectedSystems() == null
                                ? List.of()
                                : Arrays.asList(entity.getAffectedSystems());
                List<CrWatcherResponse> resolvedWatchers = watchers != null ? watchers : List.of();

                return new ChangeRequestResponse(
                                entity.getId(),
                                entity.getTitle(),
                                entity.getDescription(),
                                entity.getPriority(),
                                entity.getStatus(),
                                entity.getScheduledStart(),
                                entity.getScheduledEnd(),
                                systems,
                                entity.getScheduledEnd(),
                                entity.isSlaBreached(),
                                createdById,
                                createdByEmail,
                                createdByFullName,
                                entity.getCreatedAt(),
                                entity.getUpdatedAt(),
                                entity.getDisplayId(),
                                entity.getApprovalStatus(),
                                entity.getCompletionStatus(),
                                entity.getRequestDepartmentId(),
                                entity.getDestinationDepartmentId(),
                                entity.getRequestGroupId(),
                                entity.getDestinationGroupId(),
                                resolvedWatchers);
        }
}