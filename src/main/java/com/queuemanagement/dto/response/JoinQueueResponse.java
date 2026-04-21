package com.queuemanagement.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class JoinQueueResponse {
    private Long    tokenId;
    private Integer tokenNumber;
    private Long    position;              // 1-based
    private Integer estimatedWaitMinutes;
}