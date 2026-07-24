package io.audita.api.dto.request;

import jakarta.validation.constraints.Size;

public record RejectChangeRequestRequest(
                @Size(max = 2000) String reason) {
}
