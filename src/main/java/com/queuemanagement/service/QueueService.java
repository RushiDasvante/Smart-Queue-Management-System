package com.queuemanagement.service;

import com.queuemanagement.dto.request.CreateQueueRequest;
import com.queuemanagement.dto.request.UpdateQueueStatusRequest;
import com.queuemanagement.dto.response.OpenQueueResponse;
import com.queuemanagement.dto.response.QueueResponse;
import com.queuemanagement.entity.Queue;
import com.queuemanagement.entity.User;
import com.queuemanagement.entity.enums.QueueStatus;
import com.queuemanagement.entity.enums.TokenStatus;
import com.queuemanagement.exception.QueueNotFoundException;
import com.queuemanagement.exception.UnauthorizedActionException;
import com.queuemanagement.repository.QueueRepository;
import com.queuemanagement.repository.TokenRepository;
import com.queuemanagement.util.EtaCalculator;
import com.queuemanagement.util.QueueMapper;
import com.queuemanagement.util.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.queuemanagement.dto.response.SsePayload;
import com.queuemanagement.entity.enums.QueueStatus;
//Add this import at the top:
import com.queuemanagement.dto.request.UpdateQueueSettingsRequest;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class QueueService {

    private final QueueRepository  queueRepository;
    private final TokenRepository  tokenRepository;
    private final SecurityUtils    securityUtils;
    private final EtaCalculator    etaCalculator;
    private final QueueMapper      queueMapper;
    
    private final SseService sseService;
    @Lazy
    @Autowired
    private QueueService self;
    
   
    // ── Create ───────────────────────────────────────────────────────────────

    @Transactional
    public QueueResponse createQueue(CreateQueueRequest request) {
        User provider = securityUtils.getCurrentUser();

        Queue queue = Queue.builder()
                .provider(provider)
                .name(request.getName())
                .description(request.getDescription())
                .avgServiceTimeMinutes(
                        request.getAvgServiceTimeMinutes() != null
                                ? request.getAvgServiceTimeMinutes()
                                : 5)
                .status(QueueStatus.OPEN)
                .currentTokenNumber(0)
                .build();

        Queue saved = queueRepository.save(queue);
        log.info("Queue created: id={} provider={}", saved.getId(), provider.getId());

        return queueMapper.toQueueResponse(saved);
    }

    // ── Read: provider's own queues ──────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<QueueResponse> getMyQueues() {
        Long providerId = securityUtils.getCurrentUserId();

        return queueRepository
                .findByProviderIdOrderByCreatedAtDesc(providerId)
                .stream()
                .map(queueMapper::toQueueResponse)
                .toList();
    }

    // ── Read: all open queues (customer-facing) ──────────────────────────────

    @Transactional(readOnly = true)
    public List<OpenQueueResponse> getOpenQueues() {
        return queueRepository
                .findByStatusOrderByCreatedAtDesc(QueueStatus.OPEN)
                .stream()
                .map(queue -> {
                	long waitingCount = self.getWaitingCount(queue.getId());

                	int eta = etaCalculator.calculateFromAhead(
                	        waitingCount,
                	        self.getAvgServiceTime(queue.getId()));
                    return queueMapper.toOpenQueueResponse(queue, waitingCount, eta);
                })
                .toList();
    }
    @Transactional
    @CacheEvict(
    		 value = {"waiting_count","avg_service_time"},
    		 allEntries = true
    		)
    public QueueResponse updateQueueStatus(Long queueId,
                                            UpdateQueueStatusRequest request) {
        Queue queue = getOwnedQueue(queueId);
        queue.setStatus(request.getStatus());
        Queue saved = queueRepository.save(queue);

        log.info("Queue {} status changed to {}", queueId, request.getStatus());

        // Notify all connected customers when queue closes or pauses
        if (request.getStatus() == QueueStatus.CLOSED
                || request.getStatus() == QueueStatus.PAUSED) {

            String message = request.getStatus() == QueueStatus.CLOSED
                    ? "This queue has been closed by the provider."
                    : "This queue has been paused. Please wait for updates.";

            SsePayload payload = SsePayload.builder()
                    .status(null)       // no token status change, queue-level event
                    .message(message)
                    .build();

            sseService.broadcastQueueUpdate(queueId, payload);
        }

        return queueMapper.toQueueResponse(saved);
    }

    // ── Internal helpers ─────────────────────────────────────────────────────

    /**
     * Loads a queue and verifies the current user owns it.
     * Used by any provider operation that modifies a queue.
     */
    public Queue getOwnedQueue(Long queueId) {
        Long providerId = securityUtils.getCurrentUserId();

        return queueRepository.findByIdAndProviderId(queueId, providerId)
                .orElseThrow(() -> {
                    // Distinguish "not found" from "found but not yours"
                    boolean exists = queueRepository.existsById(queueId);
                    if (!exists) return new QueueNotFoundException(queueId);
                    return new UnauthorizedActionException(
                            "You do not own queue with id: " + queueId);
                });
    }

    /**
     * Returns the queue by id — no ownership check.
     * Used by customer-facing operations.
     */
    public Queue getQueueOrThrow(Long queueId) {
        return queueRepository.findById(queueId)
                .orElseThrow(() -> new QueueNotFoundException(queueId));
    }

    // ── Redis-cached reads ───────────────────────────────────────────────────

    @Cacheable(value="waiting_count",
    		key="'queue:' + #queueId + ':waiting_count'")
    		public long getWaitingCount(Long queueId){
    		   return tokenRepository.countByQueueIdAndStatus(
    		          queueId, TokenStatus.WAITING);
    		}

    @Cacheable(value="avg_service_time",
    		key="'queue:' + #queueId + ':avg_service_time'")
    		public int getAvgServiceTime(Long queueId){
    		   return queueRepository.findById(queueId)
    		           .map(Queue::getAvgServiceTimeMinutes)
    		           .orElse(5);
    		}

    @CacheEvict(
    		 value={"waiting_count","avg_service_time"},
    		 allEntries=true
    		)
    		public void evictQueueCaches(Long queueId){
    		   log.debug("Cache evicted");
    		}

 

    // Add this method to the QueueService class:

    @Transactional
    @CacheEvict(value = "avg_service_time", key = "#queueId")
    public QueueResponse updateQueueSettings(Long queueId,
                                              UpdateQueueSettingsRequest request) {
        Queue queue = getOwnedQueue(queueId);

        if (request.getName() != null) {
            queue.setName(request.getName());
        }
        if (request.getDescription() != null) {
            queue.setDescription(request.getDescription());
        }
        if (request.getAvgServiceTimeMinutes() != null) {
            queue.setAvgServiceTimeMinutes(request.getAvgServiceTimeMinutes());
        }

        Queue saved = queueRepository.save(queue);
        log.info("Queue {} settings updated", queueId);
        return queueMapper.toQueueResponse(saved);
    }

    
}