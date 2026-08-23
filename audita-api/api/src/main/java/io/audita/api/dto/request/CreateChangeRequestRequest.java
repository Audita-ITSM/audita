package io.audita.api.dto.request;

import io.audita.domain.model.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record CreateChangeRequestRequest(
                @NotBlank @Size(max = 500) String title,
                String description,
                Priority priority,
                OffsetDateTime scheduledStart,
                OffsetDateTime scheduledEnd,
                List<String> affectedSystems,
                UUID requestDepartmentId,
                UUID destinationDepartmentId,
                UUID requestGroupId,
                UUID destinationGroupId) {
}