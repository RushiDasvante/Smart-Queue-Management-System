package com.queuemanagement.dto.request;

import com.queuemanagement.entity.enums.TokenStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateTokenStatusRequest {

    // Providers can only set: SERVING, DONE, SKIPPED, NO_SHOW
    // WAITING is an initial state — not settable via this endpoint
    @NotNull(message = "Status is required")
    private TokenStatus status;
}