package com.queuemanagement.scheduler;

import com.queuemanagement.dto.response.SsePayload;
import com.queuemanagement.entity.Token;
import com.queuemanagement.entity.enums.TokenStatus;
import com.queuemanagement.repository.TokenRepository;
import com.queuemanagement.service.QueueService;
import com.queuemanagement.service.SseService;
import com.queuemanagement.service.StatsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class NoShowScheduler {

    private final TokenRepository tokenRepository;
    private final QueueService    queueService;
    private final SseService      sseService;

    /**
     * Runs every 2 minutes.
     *
     * Algorithm:
     *   1. Find all SERVING tokens where calledAt is stale
     *      (now - calledAt > avgServiceTimeMinutes × 2)
     *   2. Mark each as NO_SHOW, set completedAt
     *   3. Evict the queue cache
     *   4. Broadcast updated positions to all remaining WAITING customers
     *   5. Remove the no-show customer's SSE emitter
     */
    @Scheduled(fixedDelay = 120_000)   // 2 minutes, starts after previous run finishes
    @Transactional
    public void detectNoShows() {
        log.debug("NoShowScheduler running at {}", LocalDateTime.now());

        // We fetch all stale SERVING tokens in a single query,
        // then filter per-queue using the queue's own avgServiceTimeMinutes
        // (the query uses a conservative cutoff; the per-token check is precise)
        LocalDateTime conservativeCutoff = LocalDateTime.now()
                .minusMinutes(1);  // at least 1 minute since called

        List<Token> candidates = tokenRepository
                .findStaleServingTokens(conservativeCutoff);

        if (candidates.isEmpty()) {
            log.debug("NoShowScheduler: no stale SERVING tokens found");
            return;
        }

        // Track which queues are affected so we broadcast once per queue,
        // not once per token
        Set<Long> affectedQueueIds = candidates.stream()
                .map(t -> t.getQueue().getId())
                .collect(Collectors.toSet());

        int markedCount = 0;

        for (Token token : candidates) {
            int  avgTime = token.getQueue().getAvgServiceTimeMinutes();
            long minutesSinceCalled = java.time.Duration.between(
                    token.getCalledAt(), LocalDateTime.now()).toMinutes();

            // Precise check: stale only if beyond 2× the avg service time
            if (minutesSinceCalled < avgTime * 2L) {
                affectedQueueIds.remove(token.getQueue().getId());
                continue;
            }

            token.setStatus(TokenStatus.NO_SHOW);
            token.setCompletedAt(LocalDateTime.now());
            tokenRepository.save(token);

            // Remove this customer's SSE connection
            sseService.removeEmitter(
                    token.getQueue().getId(),
                    token.getCustomer().getId());

            log.info("Token {} marked NO_SHOW (calledAt={}, minutesSinceCalled={})",
                    token.getId(), token.getCalledAt(), minutesSinceCalled);
            markedCount++;
        }

        if (markedCount == 0) {
            log.debug("NoShowScheduler: {} candidates checked, none met the threshold",
                    candidates.size());
            return;
        }

        // Post-processing per affected queue
        for (Long queueId : affectedQueueIds) {
            // Evict the waiting_count cache — no-shows don't affect WAITING
            // count directly, but the queue state has changed
            queueService.evictQueueCaches(queueId);

            // Broadcast fresh positions to every remaining WAITING customer
            broadcastPositionUpdates(queueId);
        }

        log.info("NoShowScheduler complete: {} token(s) marked NO_SHOW", markedCount);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private void broadcastPositionUpdates(Long queueId) {
        List<Token> waiting = tokenRepository
                .findWaitingTokensWithCustomer(queueId);

        if (waiting.isEmpty()) return;

        int avg = queueService.getAvgServiceTime(queueId);

        for (int i = 0; i < waiting.size(); i++) {
            Token token    = waiting.get(i);
            long  position = i + 1;
            int   eta      = (int) (position - 1) * avg;

            SsePayload payload = SsePayload.builder()
                    .position(position)
                    .estimatedWaitMinutes(eta)
                    .status(TokenStatus.WAITING)
                    .message("Queue updated. You are now at position " + position)
                    .build();

            sseService.pushToCustomer(
                    queueId,
                    token.getCustomer().getId(),
                    payload);
        }

        log.debug("NoShowScheduler: broadcast positions to {} waiting customers"
                + " in queue {}", waiting.size(), queueId);
    }
}