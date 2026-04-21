package com.queuemanagement.controller;

import com.queuemanagement.entity.Queue;
import com.queuemanagement.entity.Token;
import com.queuemanagement.entity.enums.TokenStatus;
import com.queuemanagement.exception.UnauthorizedActionException;
import com.queuemanagement.service.QueueService;
import com.queuemanagement.service.SseService;
import com.queuemanagement.service.TokenService;
import com.queuemanagement.util.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/queues")
@RequiredArgsConstructor
@Slf4j
public class SseController {

    private final SseService    sseService;
    private final QueueService  queueService;
    private final TokenService  tokenService;
    private final SecurityUtils securityUtils;

    /**
     * GET /api/queues/{queueId}/live
     *
     * Customer connects here to receive real-time position updates.
     * Spring MVC keeps the HTTP response open — no timeout on the
     * controller thread itself (the SseEmitter manages its own timeout).
     *
     * Validation before subscribing:
     *   1. Queue must exist
     *   2. Customer must have an active (WAITING or SERVING) token in this queue
     *
     * This prevents random customers from subscribing to queues they haven't joined.
     */
    @GetMapping(value = "/{queueId}/live",
                produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @PreAuthorize("hasRole('CUSTOMER')")
    public SseEmitter subscribe(@PathVariable Long queueId) {

        Long customerId = securityUtils.getCurrentUserId();

        // Validate queue exists
        Queue queue = queueService.getQueueOrThrow(queueId);

        // Validate customer has an active token in this queue
        // (prevents subscribing to arbitrary queues)
        validateActiveToken(queueId, customerId);

        log.info("SSE subscribe request queueId={} customerId={}",
                queueId, customerId);

        return sseService.subscribe(queueId, customerId);
    }

    private void validateActiveToken(Long queueId,
                                      Long customerId
                                      ) {
        // Find any token this customer has in this queue
        // We reuse the token service rather than the repository directly
        // to avoid leaking DB access into the controller layer
        boolean hasActiveToken = tokenService
                .findActiveTokenForCustomer(queueId, customerId);

        if (!hasActiveToken) {
            throw new UnauthorizedActionException(
                    "You must join the queue before subscribing to live updates. "
                            + "Queue: " );
        }
    }
}