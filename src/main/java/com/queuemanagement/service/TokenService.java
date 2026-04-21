package com.queuemanagement.service;

import com.queuemanagement.dto.request.UpdateTokenStatusRequest;
import com.queuemanagement.dto.response.*;
import com.queuemanagement.entity.Queue;
import com.queuemanagement.entity.Token;
import com.queuemanagement.entity.User;
import com.queuemanagement.entity.enums.QueueStatus;
import com.queuemanagement.entity.enums.TokenStatus;
import com.queuemanagement.exception.*;
import com.queuemanagement.repository.TokenRepository;
import com.queuemanagement.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Slf4j
public class TokenService {

    private final TokenRepository tokenRepository;
    private final QueueService    queueService;
    private final SseService      sseService;
    private final SecurityUtils   securityUtils;
    private final EtaCalculator   etaCalculator;
    private final TokenMapper     tokenMapper;

    // ── JOIN ─────────────────────────────────────────────────────────────────

    @Transactional
    public JoinQueueResponse joinQueue(Long queueId) {
        User  customer = securityUtils.getCurrentUser();
        Queue queue    = queueService.getQueueOrThrow(queueId);

        // Rule 1: queue must be OPEN
        if (queue.getStatus() != QueueStatus.OPEN) {
            throw new QueueClosedException(queueId);
        }

        // Rule 2: no duplicate active joins
        boolean alreadyActive = tokenRepository
                .existsByQueueIdAndCustomerIdAndStatusIn(
                        queueId,
                        customer.getId(),
                        List.of(TokenStatus.WAITING, TokenStatus.SERVING));
        if (alreadyActive) {
            throw new DuplicateJoinException(queueId);
        }

        // Atomically claim the next token number
        int tokenNumber = queue.nextTokenNumber();

        Token token = Token.builder()
                .queue(queue)
                .customer(customer)
                .tokenNumber(tokenNumber)
                .status(TokenStatus.WAITING)
                .joinedAt(LocalDateTime.now())
                .build();

        Token saved = tokenRepository.save(token);

        // Position = how many WAITING tokens have a smaller tokenNumber + 1
        long tokensAhead = tokenRepository
                .countTokensAheadOf(queueId, tokenNumber);
        long position    = tokensAhead + 1;
        int  eta         = etaCalculator.calculate(
                               position,
                               queue.getAvgServiceTimeMinutes());

        // Evict waiting_count cache — one more person is now waiting
        queueService.evictQueueCaches(queueId);

        log.info("Customer {} joined queue {} at position {}",
                customer.getId(), queueId, position);

        return tokenMapper.toJoinResponse(saved, position, eta);
    }

    // ── LEAVE ────────────────────────────────────────────────────────────────

    @Transactional
    public void leaveQueue(Long tokenId) {
        User  customer = securityUtils.getCurrentUser();
        Token token    = getTokenOrThrow(tokenId);

        // Ownership check
        if (!token.getCustomer().getId().equals(customer.getId())) {
            throw new UnauthorizedActionException(
                    "You do not own token with id: " + tokenId);
        }

        // Only WAITING tokens can be voluntarily left
        if (token.getStatus() != TokenStatus.WAITING) {
            throw new InvalidTokenOperationException(
                    "Cannot leave queue. Token status is: "
                            + token.getStatus()
                            + ". Only WAITING tokens can be cancelled.");
        }

        token.setStatus(TokenStatus.SKIPPED);
        token.setCompletedAt(LocalDateTime.now());
        tokenRepository.save(token);

        Long queueId = token.getQueue().getId();

        // Evict cache and recalculate ETAs for everyone still waiting
        queueService.evictQueueCaches(queueId);
        broadcastUpdatedPositions(queueId);

        // Remove SSE emitter for this customer
        sseService.removeEmitter(queueId, customer.getId());

        log.info("Customer {} left queue {} (token {})",
                customer.getId(), queueId, tokenId);
    }

    // ── UPDATE TOKEN STATUS (provider) ───────────────────────────────────────

    @Transactional
    public TokenResponse updateTokenStatus(Long tokenId,
                                            UpdateTokenStatusRequest request) {
        // Validate the provider owns the queue this token belongs to
        Token token = getTokenOrThrow(tokenId);
        Queue queue = token.getQueue();

        // This also enforces ownership — throws if provider doesn't own the queue
        queueService.getOwnedQueue(queue.getId());

        TokenStatus newStatus = request.getStatus();
        TokenStatus oldStatus = token.getStatus();

        validateStatusTransition(oldStatus, newStatus);

        applyStatusChange(token, newStatus);
        Token saved = tokenRepository.save(token);

        Long queueId = queue.getId();

        // Post-save side effects depending on the new status
        switch (newStatus) {

        case SERVING -> {

            SsePayload calledPayload = SsePayload.builder()
                    .position(0L)
                    .estimatedWaitMinutes(0)
                    .status(TokenStatus.SERVING)
                    .message("Your token #" + token.getTokenNumber()
                            + " is being called. Please proceed.")
                    .build();

            // Notify customer being served
            sseService.pushToCustomer(
                    queueId,
                    token.getCustomer().getId(),
                    calledPayload
            );

            // NEW: shift positions for everyone still waiting
            queueService.evictQueueCaches(queueId);
            broadcastUpdatedPositions(queueId);
        }}
        log.info("Token {} status changed {} → {} in queue {}",
                tokenId, oldStatus, newStatus, queueId);

        // Return the token with its current position (0 if no longer WAITING)
        long tokensAhead = token.getStatus() == TokenStatus.WAITING
                ? tokenRepository.countTokensAheadOf(
                        queueId, token.getTokenNumber())
                : 0;
        int eta = etaCalculator.calculateFromAhead(
                tokensAhead, queue.getAvgServiceTimeMinutes());

        return tokenMapper.toTokenResponse(saved, tokensAhead + 1, eta);
    }

    // ── GET POSITION ─────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public TokenPositionResponse getTokenPosition(Long tokenId) {
        User  customer = securityUtils.getCurrentUser();
        Token token    = getTokenOrThrow(tokenId);

        if (!token.getCustomer().getId().equals(customer.getId())) {
            throw new UnauthorizedActionException(
                    "You do not own token with id: " + tokenId);
        }

        Queue queue      = token.getQueue();
        queueService.getWaitingCount(queue.getId());

        long  tokensAhead = tokenRepository.countTokensAheadOf(
                                queue.getId(), token.getTokenNumber());
        int   eta         = etaCalculator.calculateFromAhead(
                                tokensAhead, queue.getAvgServiceTimeMinutes());

        return tokenMapper.toPositionResponse(
                token, tokensAhead, eta, queue.getStatus());
    }

    // ── GET TOKENS FOR QUEUE (provider) ──────────────────────────────────────

    @Transactional(readOnly = true)
    public QueueTokensResponse getQueueTokens(Long queueId) {
        // Ownership check
        queueService.getOwnedQueue(queueId);

        List<Token> allTokens = tokenRepository
                .findByQueueIdOrderByTokenNumberAsc(queueId);

        Queue queue = queueService.getQueueOrThrow(queueId);
        int   avg   = queue.getAvgServiceTimeMinutes();

        // Partition into status buckets and compute per-token ETA
        List<Token> waiting = allTokens.stream()
                .filter(t -> t.getStatus() == TokenStatus.WAITING)
                .toList();

        // Assign 1-based positions to waiting tokens in order
        List<TokenResponse> waitingResponses = IntStream
                .range(0, waiting.size())
                .mapToObj(i -> {
                    Token t   = waiting.get(i);
                    long  pos = i + 1;
                    int   eta = etaCalculator.calculate(pos, avg);
                    return tokenMapper.toTokenResponse(t, pos, eta);
                })
                .toList();

        return QueueTokensResponse.builder()
                .waiting(waitingResponses)
                .serving(filterAndMap(allTokens, TokenStatus.SERVING, avg))
                .done(filterAndMap(allTokens, TokenStatus.DONE, avg))
                .skipped(filterAndMap(allTokens, TokenStatus.SKIPPED, avg))
                .noShow(filterAndMap(allTokens, TokenStatus.NO_SHOW, avg))
                .build();
    }

    // ── INTERNAL HELPERS ─────────────────────────────────────────────────────

    public Token getTokenOrThrow(Long tokenId) {
        return tokenRepository.findById(tokenId)
                .orElseThrow(() -> new TokenNotFoundException(tokenId));
    }

    /**
     * Validate that a status transition is legal.
     * Only these transitions are permitted from the provider endpoint:
     *
     *   WAITING  → SERVING
     *   WAITING  → SKIPPED      (provider skips without calling)
     *   SERVING  → DONE
     *   SERVING  → NO_SHOW
     *   SERVING  → SKIPPED      (provider dismisses after calling)
     */
    private void validateStatusTransition(TokenStatus from, TokenStatus to) {
        boolean valid = switch (from) {
            case WAITING -> to == TokenStatus.SERVING
                         || to == TokenStatus.SKIPPED;
            case SERVING -> to == TokenStatus.DONE
                         || to == TokenStatus.NO_SHOW
                         || to == TokenStatus.SKIPPED;
            default -> false; // DONE / SKIPPED / NO_SHOW are terminal
        };

        if (!valid) {
            throw new InvalidTokenOperationException(
                    "Cannot transition token from "
                            + from + " to " + to
                            + ". Invalid status transition.");
        }
    }

    /**
     * Apply the status change and set the appropriate timestamp.
     */
    private void applyStatusChange(Token token, TokenStatus newStatus) {
        token.setStatus(newStatus);
        LocalDateTime now = LocalDateTime.now();

        switch (newStatus) {
            case SERVING  -> token.setCalledAt(now);
            case DONE,
                 SKIPPED,
                 NO_SHOW  -> token.setCompletedAt(now);
            default       -> { /* WAITING has no timestamp */ }
        }
    }

    /**
     * After any status change that shifts positions,
     * push a fresh ETA update to every WAITING customer in the queue.
     */
    private void broadcastUpdatedPositions(Long queueId) {
        List<Token> waiting = tokenRepository
                .findWaitingTokensWithCustomer(queueId);

        Queue queue = queueService.getQueueOrThrow(queueId);
        int   avg   = queue.getAvgServiceTimeMinutes();

        for (int i = 0; i < waiting.size(); i++) {
            Token token      = waiting.get(i);
            long  position   = i + 1;
            int   eta        = etaCalculator.calculate(position, avg);

            SsePayload payload = SsePayload.builder()
                    .position(position)
                    .estimatedWaitMinutes(eta)
                    .status(TokenStatus.WAITING)
                    .message("Queue updated. You are now at position " + position)
                    .build();

            sseService.pushToCustomer(
                    queueId, token.getCustomer().getId(), payload);
        }
    }

    private List<TokenResponse> filterAndMap(List<Token> tokens,
                                              TokenStatus status,
                                              int avg) {
        return tokens.stream()
                .filter(t -> t.getStatus() == status)
                .map(t -> tokenMapper.toTokenResponse(t, 0L, 0))
                .toList();
    }
 // Package-level access for SseController validation check only.
 // All other callers go through service methods.
	 public TokenRepository getTokenRepository() {
	     return tokenRepository;
	 }
	 /**
	  * Returns true if the customer has a WAITING or SERVING token in this queue.
	  * Used by SseController to validate subscription eligibility.
	  */
	 public boolean findActiveTokenForCustomer(Long queueId, Long customerId) {
	     return tokenRepository.existsByQueueIdAndCustomerIdAndStatusIn(
	             queueId,
	             customerId,
	             List.of(TokenStatus.WAITING, TokenStatus.SERVING));
	 }
}