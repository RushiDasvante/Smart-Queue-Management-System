package com.queuemanagement.repository;

import com.queuemanagement.entity.QueueStats;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

@Repository
public interface QueueStatsRepository extends JpaRepository<QueueStats, Long> {

    Optional<QueueStats> findByQueueIdAndDate(Long queueId, LocalDate date);

    // Provider stats endpoint: all historical stats for a queue
    java.util.List<QueueStats> findByQueueIdOrderByDateDesc(Long queueId);
}