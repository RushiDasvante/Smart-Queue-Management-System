package com.queuemanagement.repository;

import com.queuemanagement.entity.Queue;
import com.queuemanagement.entity.enums.QueueStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QueueRepository extends JpaRepository<Queue, Long> {

    // All queues owned by a specific provider
    List<Queue> findByProviderIdOrderByCreatedAtDesc(Long providerId);

    // All currently open queues (used by GET /api/queues/open)
    List<Queue> findByStatusOrderByCreatedAtDesc(QueueStatus status);

    // Ownership check — used in service to validate provider owns this queue
    Optional<Queue> findByIdAndProviderId(Long queueId, Long providerId);

    // Fetch with tokens eagerly to avoid N+1 in the stats endpoint
    @Query("""
        SELECT q FROM Queue q
        LEFT JOIN FETCH q.tokens t
        WHERE q.id = :queueId
    """)
    Optional<Queue> findByIdWithTokens(Long queueId);

    // Used by the daily stats scheduler: all queues that had any token today
 // Replace the existing findAllActiveToday query with this:
    @Query("""
        SELECT DISTINCT q FROM Queue q
        JOIN FETCH q.provider
        JOIN q.tokens t
        WHERE CAST(t.joinedAt AS date) = :date
    """)
    List<Queue> findAllActiveOnDate(@Param("date") java.time.LocalDate date);
}