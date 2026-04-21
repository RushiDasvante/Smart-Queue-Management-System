package com.queuemanagement.dto.response;

import lombok.Builder;
import lombok.Getter;

// Leaner projection for GET /api/queues/open — no internal counter exposed
@Getter
@Builder
public class OpenQueueResponse {
    private Long    id;
    private String  name;
    private String  description;
    private String  providerName;
    private Integer avgServiceTimeMinutes;
    private Long    currentQueueLength;   // count of WAITING tokens
    private Integer estimatedWaitMinutes; // length × avgServiceTime
}