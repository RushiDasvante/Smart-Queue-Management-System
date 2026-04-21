package com.queuemanagement.entity;

import com.queuemanagement.entity.enums.TokenStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "tokens", indexes = {
        @Index(name = "idx_tokens_queue_id",   columnList = "queue_id"),
        @Index(name = "idx_tokens_customer_id",columnList = "customer_id"),
        @Index(name = "idx_tokens_status",     columnList = "status"),
        // Most-queried combo: all WAITING tokens in a queue, ordered by position
        @Index(name = "idx_tokens_queue_status", columnList = "queue_id, status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Token {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "queue_id", nullable = false)
    private Queue queue;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private User customer;

    // The sequential number shown to the customer (e.g. "Token #42")
    @Column(name = "token_number", nullable = false)
    private Integer tokenNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private TokenStatus status = TokenStatus.WAITING;

    // Timestamps — only set when entering that state
    @Column(name = "joined_at", nullable = false)
    private LocalDateTime joinedAt;

    // Set when provider calls this token (SERVING)
    @Column(name = "called_at")
    private LocalDateTime calledAt;

    // Set when provider marks DONE / SKIPPED / NO_SHOW
    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}