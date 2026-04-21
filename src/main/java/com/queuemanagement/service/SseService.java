package com.queuemanagement.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.queuemanagement.dto.response.SsePayload;
import com.queuemanagement.entity.enums.TokenStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
@RequiredArgsConstructor
public class SseService {

    private final ObjectMapper objectMapper;

    @Value("${app.sse.timeout-ms}")
    private long sseTimeoutMs;

    /**
     * Two-level map: queueId → (customerId → SseEmitter)
     * ConcurrentHashMap at both levels — multiple threads write here
     * (scheduler, token status updates, customer connections).
     */
    private final Map<Long, Map<Long, SseEmitter>> emitterRegistry =
            new ConcurrentHashMap<>();

    // ── Subscribe ────────────────────────────────────────────────────────────

    /**
     * Called by the SSE controller when a customer opens a connection.
     * Returns an emitter the controller hands back to Spring MVC,
     * which keeps the HTTP response open and flushes events as they arrive.
     */
    public SseEmitter subscribe(Long queueId, Long customerId) {

        // Remove any stale emitter for this customer before creating a new one
        removeEmitter(queueId, customerId);

        SseEmitter emitter = new SseEmitter(sseTimeoutMs);

        // Register cleanup callbacks so dead emitters are removed automatically
        emitter.onCompletion(() -> {
            removeEmitter(queueId, customerId);
            log.debug("SSE completed  queueId={} customerId={}", queueId, customerId);
        });
        emitter.onTimeout(() -> {
            removeEmitter(queueId, customerId);
            log.debug("SSE timed out  queueId={} customerId={}", queueId, customerId);
        });
        emitter.onError(ex -> {
            removeEmitter(queueId, customerId);
            log.debug("SSE error      queueId={} customerId={} error={}",
                    queueId, customerId, ex.getMessage());
        });

        // Store in the registry
        emitterRegistry
                .computeIfAbsent(queueId, k -> new ConcurrentHashMap<>())
                .put(customerId, emitter);

        // Send an immediate confirmation event so the client knows the
        // connection is alive (also prevents some proxies from closing
        // the connection before the first real event arrives)
        SsePayload welcome = SsePayload.builder()
                .status(TokenStatus.WAITING)
                .message("Connected to queue " + queueId
                        + ". You will receive live position updates here.")
                .build();
        sendToEmitter(emitter, "connected", welcome, queueId, customerId);

        log.info("SSE subscribed queueId={} customerId={} activeInQueue={}",
                queueId, customerId,
                emitterRegistry.getOrDefault(queueId,
                        Map.of()).size());

        return emitter;
    }

    // ── Push to a single customer ────────────────────────────────────────────

    /**
     * Sends a targeted event to one customer in a queue.
     * Used when:
     *   - a token transitions to SERVING (call that specific customer)
     *   - broadcastUpdatedPositions sends individual ETAs per customer
     */
    public void pushToCustomer(Long queueId, Long customerId,
                                SsePayload payload) {
        Map<Long, SseEmitter> queueEmitters =
                emitterRegistry.get(queueId);
        if (queueEmitters == null) return;

        SseEmitter emitter = queueEmitters.get(customerId);
        if (emitter == null) return;

        sendToEmitter(emitter, "position-update", payload, queueId, customerId);
    }

    // ── Broadcast to all customers in a queue ────────────────────────────────

    /**
     * Sends the same payload to every connected customer in a queue.
     * Used when the queue itself changes state (CLOSED, PAUSED).
     */
    public void broadcastQueueUpdate(Long queueId, SsePayload payload) {
        Map<Long, SseEmitter> queueEmitters =
                emitterRegistry.get(queueId);
        if (queueEmitters == null || queueEmitters.isEmpty()) return;

        log.debug("SSE broadcast  queueId={} recipients={}",
                queueId, queueEmitters.size());

        // Iterate over a snapshot to avoid ConcurrentModificationException
        // if a callback removes an entry mid-iteration
        queueEmitters.forEach((customerId, emitter) ->
                sendToEmitter(emitter, "queue-update", payload,
                        queueId, customerId));
    }

    // ── Remove emitter ───────────────────────────────────────────────────────

    /**
     * Removes and completes the emitter for a customer.
     * Safe to call even if no emitter exists (e.g. customer not connected).
     */
    public void removeEmitter(Long queueId, Long customerId) {
        Map<Long, SseEmitter> queueEmitters =
                emitterRegistry.get(queueId);
        if (queueEmitters == null) return;

        SseEmitter emitter = queueEmitters.remove(customerId);
        if (emitter != null) {
            try {
                emitter.complete();
            } catch (Exception ignored) {
                // Already completed or timed out — safe to ignore
            }
        }

        // Clean up the queue-level map if it is now empty
        queueEmitters.computeIfPresent(queueId, (k, v) -> {
            //if (v.isEmpty()) return null; // removes the key
            return v;
        });
    }

    // ── Internal send helper ─────────────────────────────────────────────────

    private void sendToEmitter(SseEmitter emitter,
                                String     eventName,
                                SsePayload payload,
                                Long       queueId,
                                Long       customerId) {
        try {
            String json = objectMapper.writeValueAsString(payload);

            emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(json));

        } catch (IOException e) {
            // Connection was closed by the client — clean up
            log.debug("SSE send failed (client disconnected) "
                    + "queueId={} customerId={}", queueId, customerId);
            removeEmitter(queueId, customerId);

        } catch (Exception e) {
            log.warn("SSE unexpected error queueId={} customerId={} error={}",
                    queueId, customerId, e.getMessage());
            removeEmitter(queueId, customerId);
        }
    }

    // ── Diagnostics ──────────────────────────────────────────────────────────

    /** Returns how many customers are actively connected to a queue. */
    public int getActiveConnectionCount(Long queueId) {
        return emitterRegistry
                .getOrDefault(queueId, Map.of())
                .size();
    }
}