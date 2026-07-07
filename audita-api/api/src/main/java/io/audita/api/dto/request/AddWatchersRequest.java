package io.audita.api.dto.request;

import jakarta.validation.constraints.AssertTrue;

import java.util.List;
import java.util.UUID;

public record AddWatchersRequest(
                List<UUID> userIds,
                List<UUID> groupIds) {
        public AddWatchersRequest {
                userIds = userIds == null ? List.of() : userIds;
                groupIds = groupIds == null ? List.of() : groupIds;
        }

        @AssertTrue(message = "At least one userId or groupId is required")
        public boolean hasWatcherTargets() {
                return !userIds.isEmpty() || !groupIds.isEmpty();
        }
}
