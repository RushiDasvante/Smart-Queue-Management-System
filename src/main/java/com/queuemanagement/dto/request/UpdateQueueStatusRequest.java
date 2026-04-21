package com.queuemanagement.dto.request;

import com.queuemanagement.entity.enums.QueueStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateQueueStatusRequest {

    @NotNull(message = "Status is required (OPEN, CLOSED, or PAUSED)")
    private QueueStatus status;
}