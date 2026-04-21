package com.queuemanagement.entity;

import com.queuemanagement.entity.enums.QueueStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "queues", indexes = {
        @Index(name = "idx_queues_provider_id", columnList = "provider_id"),
        @Index(name = "idx_queues_status",      columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Queue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Owner of this queue (a PROVIDER user)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "provider_id", nullable = false)
    private User provider;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 500)
    private String description;

    // Used for ETA calculation: waitMinutes = (position - 1) × this value
    @Column(name = "avg_service_time_minutes", nullable = false)
    @Builder.Default
    private Integer avgServiceTimeMinutes = 5;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private QueueStatus status = QueueStatus.OPEN;

    // Monotonically increasing counter — never reset, never reused
    @Column(name = "current_token_number", nullable = false)
    @Builder.Default
    private Integer currentTokenNumber = 0;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "queue",
               cascade = CascadeType.ALL,
               fetch = FetchType.LAZY,
               orphanRemoval = true)
    @Builder.Default
    private List<Token> tokens = new ArrayList<>();

    @OneToMany(mappedBy = "queue",
               cascade = CascadeType.ALL,
               fetch = FetchType.LAZY,
               orphanRemoval = true)
    @Builder.Default
    private List<QueueStats> stats = new ArrayList<>();

    // ── Helper: atomically increment and return the next token number ──
    public int nextTokenNumber() {
        this.currentTokenNumber++;
        return this.currentTokenNumber;
    }
}