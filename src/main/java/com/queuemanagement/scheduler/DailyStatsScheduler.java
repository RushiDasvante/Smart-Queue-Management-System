package com.queuemanagement.scheduler;

import com.queuemanagement.entity.Queue;
import com.queuemanagement.repository.QueueRepository;
import com.queuemanagement.service.StatsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class DailyStatsScheduler {

    private final QueueRepository queueRepository;
    private final StatsService    statsService;

    /**
     * Runs at midnight every day (00:00:00 server time).
     *
     * For every queue that had at least one token today:
     *   1. Count completed tokens (DONE)
     *   2. Count no-shows
     *   3. Calculate average wait time (completedAt - joinedAt for DONE tokens)
     *   4. Find peak hour (hour 0-23 with most token joins)
     *   5. Persist or update the QueueStats row for today's date
     *
     * Uses an upsert pattern in StatsService so reruns are idempotent
     * (safe to trigger manually for testing without creating duplicates).
     */
    @Scheduled(cron = "0 0 0 * * *")  // midnight every day
    public void persistDailyStats() {
        LocalDate today = LocalDate.now().minusDays(1);
        // Note: at midnight, "today" has just ended — we persist
        // stats for the day that just completed (yesterday from the
        // perspective of the new day, but the tokens have joinedAt
        // on "today" since we haven't crossed midnight yet when
        // the CURRENT_DATE queries run).
        // Using LocalDate.now() here is correct because the cron
        // fires at 00:00:00 — the DB CURRENT_DATE at that instant
        // is still the day being summarised on most systems.
        // If you observe off-by-one issues, switch to LocalDate.now().minusDays(1).

        log.info("DailyStatsScheduler running for date={}", today);

        List<Queue> activeQueues = queueRepository.findAllActiveOnDate(LocalDate.now());

        if (activeQueues.isEmpty()) {
            log.info("DailyStatsScheduler: no active queues today, nothing to persist");
            return;
        }

        int successCount = 0;
        int errorCount   = 0;

        for (Queue queue : activeQueues) {
            try {
                statsService.persistDailyStats(queue.getId(), LocalDate.now());
                successCount++;
            } catch (Exception e) {
                // Log and continue — one queue failing must not abort the rest
                log.error("DailyStatsScheduler: failed for queue {} — {}",
                        queue.getId(), e.getMessage(), e);
                errorCount++;
            }
        }

        log.info("DailyStatsScheduler complete: {} succeeded, {} failed "
                + "(date={})", successCount, errorCount, today);
    }

    /**
     * Manual trigger endpoint support — called by the admin controller below.
     * Idempotent: safe to call multiple times for the same date.
     */
    public void runNow() {
        log.info("DailyStatsScheduler manually triggered at {}",
                LocalDateTime.now());
        persistDailyStats();
    }
}