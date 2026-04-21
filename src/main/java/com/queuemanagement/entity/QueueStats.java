package com.queuemanagement.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "queue_stats",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_queue_stats_queue_date",
                columnNames = {"queue_id", "date"}
        ),
        indexes = {
                @Index(name = "idx_queue_stats_queue_id", columnList = "queue_id"),
                @Index(name = "idx_queue_stats_date",     columnList = "date")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QueueStats {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "queue_id", nullable = false)
    private Queue queue;

    @Column(nullable = false)
    private LocalDate date;

    @Column(name = "total_served", nullable = false)
    @Builder.Default
    private Integer totalServed = 0;

    @Column(name = "total_no_shows", nullable = false)
    @Builder.Default
    private Integer totalNoShows = 0;

    // Rolling average in minutes (completedAt - joinedAt for DONE tokens)
    @Column(name = "avg_wait_time_minutes")
    private Double avgWaitTimeMinutes;

    // Hour 0-23 when most tokens joined today
    @Column(name = "peak_hour")
    private Integer peakHour;
}