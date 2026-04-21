package com.queuemanagement.service;

import com.queuemanagement.dto.response.QueueStatsResponse;
import com.queuemanagement.entity.Queue;
import com.queuemanagement.entity.QueueStats;
import com.queuemanagement.repository.QueueStatsRepository;
import com.queuemanagement.repository.TokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
@Service
@RequiredArgsConstructor
@Slf4j
public class StatsService {

    private final QueueStatsRepository queueStatsRepository;
    private final TokenRepository      tokenRepository;
    @Lazy
    @Autowired
    private QueueService queueService;
    // ── Live stats for today (provider dashboard) ────────────────────────────

    @Transactional(readOnly = true)
    public QueueStatsResponse getTodayStats(Long queueId) {

        // Ownership check — provider must own this queue
        Queue queue = queueService.getOwnedQueue(queueId);

        // Live counts straight from the DB (not cached — always fresh)
        long totalServed   = tokenRepository.countCompletedToday(queueId);
        long totalNoShows  = tokenRepository.countNoShowsToday(queueId);
        long waitingCount  = queueService.getWaitingCount(queueId);
        Double avgWait     = tokenRepository.avgWaitTimeMinutesToday(queueId);

        // Peak hour — comes from the persisted QueueStats row if midnight
        // scheduler has already run, otherwise calculated live
        Integer peakHour = getPeakHour(queueId);

        return QueueStatsResponse.builder()
                .queueId(queueId)
                .queueName(queue.getName())
                .totalServed((int) totalServed)
                .totalNoShows((int) totalNoShows)
                .avgWaitTimeMinutes(avgWait != null
                        ? Math.round(avgWait * 10.0) / 10.0  // 1 decimal place
                        : null)
                .currentQueueLength(waitingCount)
                .peakHour(peakHour)
                .build();
    }

    // ── Called by the midnight scheduler to persist daily snapshot ───────────

    @Transactional
    public void persistDailyStats(Long queueId, LocalDate date) {

        Queue queue = queueService.getQueueOrThrow(queueId);

        long   served    = tokenRepository.countCompletedToday(queueId);
        long   noShows   = tokenRepository.countNoShowsToday(queueId);
        Double avgWait   = tokenRepository.avgWaitTimeMinutesToday(queueId);
        Integer peakHour = getPeakHourFromDb(queueId);

        // Upsert — if a row already exists for this queue+date, update it
        QueueStats stats = queueStatsRepository
                .findByQueueIdAndDate(queueId, date)
                .orElse(QueueStats.builder()
                        .queue(queue)
                        .date(date)
                        .build());

        stats.setTotalServed((int) served);
        stats.setTotalNoShows((int) noShows);
        stats.setAvgWaitTimeMinutes(avgWait);
        stats.setPeakHour(peakHour);

        queueStatsRepository.save(stats);

        log.info("Daily stats persisted for queue {} date={} served={} noShows={}",
                queueId, date, served, noShows);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    /**
     * Returns today's peak hour.
     * First checks whether a persisted QueueStats row exists (written by
     * the scheduler at midnight). If not, queries live from tokens.
     */
    private Integer getPeakHour(Long queueId) {
        Optional<QueueStats> persisted = queueStatsRepository
                .findByQueueIdAndDate(queueId, LocalDate.now());

        if (persisted.isPresent() && persisted.get().getPeakHour() != null) {
            return persisted.get().getPeakHour();
        }
        return getPeakHourFromDb(queueId);
    }

    private Integer getPeakHourFromDb(Long queueId) {

        Optional<Object[]> result = tokenRepository.findPeakHourToday(queueId);

        if(result.isEmpty()) {
            return null;
        }

        Object[] row = result.get();

        if(row.length == 0 || row[0] == null) {
            return null;
        }

        // Handle nested Object[]
        if(row[0] instanceof Object[]) {
            Object[] nested = (Object[]) row[0];
            return Integer.parseInt(nested[0].toString());
        }

        return Integer.parseInt(row[0].toString());
    }
}