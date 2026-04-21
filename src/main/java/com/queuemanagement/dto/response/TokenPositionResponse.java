package com.queuemanagement.dto.response;

import com.queuemanagement.entity.enums.QueueStatus;
import com.queuemanagement.entity.enums.TokenStatus;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class TokenPositionResponse {
    private Integer     tokenNumber;
    private Long        currentPosition;   // 1-based; 0 means currently being served
    private Integer     estimatedWaitMinutes;
    private QueueStatus queueStatus;
    private TokenStatus tokenStatus;
    private Long        tokensAhead;
}