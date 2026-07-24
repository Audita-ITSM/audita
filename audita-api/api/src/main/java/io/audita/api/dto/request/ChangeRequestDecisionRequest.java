package io.audita.api.dto.request;

import jakarta.validation.constraints.Size;

public record ChangeRequestDecisionRequest(
        @Size(max = 2000) String comment) {
}
