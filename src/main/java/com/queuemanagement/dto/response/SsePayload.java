package com.queuemanagement.dto.response;

import com.queuemanagement.entity.enums.TokenStatus;
import lombok.Builder;
import lombok.Getter;

// The JSON object pushed over SSE to each waiting customer
import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.ToString;

@Getter
@Builder
@ToString   // ← add this
public class SsePayload {
    private Long        position;
    private Integer     estimatedWaitMinutes;
    private TokenStatus status;
    private String      message;
}