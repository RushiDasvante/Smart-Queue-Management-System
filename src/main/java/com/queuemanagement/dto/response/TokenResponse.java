package com.queuemanagement.dto.response;

import com.queuemanagement.entity.enums.TokenStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

// Used by provider's GET /api/queues/{queueId}/tokens
@Getter
@Builder
public class TokenResponse {
    private Long         id;
    private Integer      tokenNumber;
    private TokenStatus  status;
    private String       customerName;
    private Long         customerId;
    private Long         position;          // only meaningful when WAITING
    private Integer      estimatedWaitMinutes;
    private LocalDateTime joinedAt;
    private LocalDateTime calledAt;
    private LocalDateTime completedAt;
}