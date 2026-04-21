package com.queuemanagement.util;

import com.queuemanagement.dto.response.OpenQueueResponse;
import com.queuemanagement.dto.response.QueueResponse;
import com.queuemanagement.entity.Queue;
import org.springframework.stereotype.Component;

@Component
public class QueueMapper {

    public QueueResponse toQueueResponse(Queue queue) {
        return QueueResponse.builder()
                .id(queue.getId())
                .name(queue.getName())
                .description(queue.getDescription())
                .avgServiceTimeMinutes(queue.getAvgServiceTimeMinutes())
                .status(queue.getStatus())
                .currentTokenNumber(queue.getCurrentTokenNumber())
                .providerName(queue.getProvider().getName())
                .providerId(queue.getProvider().getId())
                .createdAt(queue.getCreatedAt())
                .updatedAt(queue.getUpdatedAt())
                .build();
    }

    public OpenQueueResponse toOpenQueueResponse(Queue queue,
                                                  long waitingCount,
                                                  int estimatedWait) {
        return OpenQueueResponse.builder()
                .id(queue.getId())
                .name(queue.getName())
                .description(queue.getDescription())
                .providerName(queue.getProvider().getName())
                .avgServiceTimeMinutes(queue.getAvgServiceTimeMinutes())
                .currentQueueLength(waitingCount)
                .estimatedWaitMinutes(estimatedWait)
                .build();
    }
}