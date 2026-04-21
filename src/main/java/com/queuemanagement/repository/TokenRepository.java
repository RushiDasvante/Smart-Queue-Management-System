package com.queuemanagement.repository;

import com.queuemanagement.entity.Queue;
import com.queuemanagement.entity.Token;
import com.queuemanagement.entity.enums.TokenStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TokenRepository extends JpaRepository<Token, Long> {

    // All tokens for a queue filtered by status — used by provider dashboard
    List<Token> findByQueueIdAndStatusOrderByTokenNumberAsc(
            Long queueId, TokenStatus status);

    // All tokens for a queue (all statuses) — grouped query in service layer
    List<Token> findByQueueIdOrderByTokenNumberAsc(Long queueId);

    // Duplicate-join guard: does this customer already have an active token here?
    boolean existsByQueueIdAndCustomerIdAndStatusIn(
            Long queueId, Long customerId, List<TokenStatus> statuses);

    // Count of WAITING tokens in a queue — used for ETA and live display
    long countByQueueIdAndStatus(Long queueId, TokenStatus status);

    // Position of a specific token among WAITING tokens
    // (how many WAITING tokens have a smaller tokenNumber)
    @Query("""
        SELECT COUNT(t) FROM Token t
        WHERE t.queue.id = :queueId
          AND t.status = 'WAITING'
          AND t.tokenNumber < :tokenNumber
    """)
    long countTokensAheadOf(
            @Param("queueId") Long queueId,
            @Param("tokenNumber") int tokenNumber);

    // All WAITING tokens in a queue ordered for ETA broadcasting
    List<Token> findByQueueIdAndStatusOrderByTokenNumberAsc(
            Long queueId, String status);   // overload handled by the one above

    // No-show detection: tokens currently SERVING where calledAt is stale
 // Replace the existing findStaleServingTokens query with this:
 // Replace the existing findStaleServingTokens query with this:
    @Query("""
        SELECT t FROM Token t
        JOIN FETCH t.queue q
        JOIN FETCH t.customer c
        WHERE t.status = 'SERVING'
          AND t.calledAt < :cutoff
    """)
    List<Token> findStaleServingTokens(@Param("cutoff") LocalDateTime cutoff);
    // Next WAITING token in a queue (lowest tokenNumber)
    @Query("""
        SELECT t FROM Token t
        WHERE t.queue.id = :queueId
          AND t.status = 'WAITING'
        ORDER BY t.tokenNumber ASC
        LIMIT 1
    """)
    Optional<Token> findNextWaiting(@Param("queueId") Long queueId);

    // Stats queries used by the daily scheduler
    @Query("""
        SELECT COUNT(t) FROM Token t
        WHERE t.queue.id = :queueId
          AND t.status = 'DONE'
          AND CAST(t.completedAt AS date) = CURRENT_DATE
    """)
    long countCompletedToday(@Param("queueId") Long queueId);

    @Query("""
        SELECT COUNT(t) FROM Token t
        WHERE t.queue.id = :queueId
          AND t.status = 'NO_SHOW'
          AND CAST(t.completedAt AS date) = CURRENT_DATE
    """)
    long countNoShowsToday(@Param("queueId") Long queueId);

    @Query("""
        SELECT AVG(
            FUNCTION('TIMESTAMPDIFF', MINUTE, t.joinedAt, t.completedAt)
        )
        FROM Token t
        WHERE t.queue.id = :queueId
          AND t.status = 'DONE'
          AND CAST(t.completedAt AS date) = CURRENT_DATE
    """)
    Double avgWaitTimeMinutesToday(@Param("queueId") Long queueId);

    // Peak hour: which hour (0-23) had the most joins today
    @Query(value = """
        SELECT HOUR(joined_at) AS hr, COUNT(*) AS cnt
        FROM tokens
        WHERE queue_id = :queueId
          AND DATE(joined_at) = CURDATE()
        GROUP BY hr
        ORDER BY cnt DESC
        LIMIT 1
    """, nativeQuery = true)
    
    Optional<Object[]> findPeakHourToday(@Param("queueId") Long queueId);

    // All WAITING tokens — used for ETA recalculation broadcast
    @Query("""
        SELECT t FROM Token t
        JOIN FETCH t.customer
        WHERE t.queue.id = :queueId
          AND t.status = 'WAITING'
        ORDER BY t.tokenNumber ASC
    """)
    List<Token> findWaitingTokensWithCustomer(@Param("queueId") Long queueId);
 // Replace the existing findAllActiveToday query with this:
    @Query("""
        SELECT DISTINCT q FROM Queue q
        JOIN FETCH q.provider
        JOIN q.tokens t
        WHERE CAST(t.joinedAt AS date) = :date
    """)
    List<Queue> findAllActiveOnDate(@Param("date") java.time.LocalDate date);
}