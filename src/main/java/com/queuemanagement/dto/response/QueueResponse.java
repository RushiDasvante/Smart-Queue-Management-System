package com.queuemanagement.dto.response;

import com.queuemanagement.entity.enums.QueueStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class QueueResponse {
    private Long        id;
    private String      name;
    private String      description;
    private Integer     avgServiceTimeMinutes;
    private QueueStatus status;
    private Integer     currentTokenNumber;
    private String      providerName;
    private Long        providerId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}