package com.queuemanagement.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class QueueStatsResponse {
    private Long    queueId;
    private String  queueName;
    private Integer totalServed;
    private Integer totalNoShows;
    private Double  avgWaitTimeMinutes;
    private Long    currentQueueLength;
    private Integer peakHour;              // 0-23, nullable if no data yet today
}