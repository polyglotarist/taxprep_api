package com.taxprep.api.entity;

import com.taxprep.api.enums.EngagementStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Append-only audit row: who moved an engagement from which status to which, and why. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "engagement_status_change")
public class EngagementStatusChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "engagement_id", nullable = false)
    private Long engagementId;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private EngagementStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EngagementStatus toStatus;

    @Column(nullable = false)
    private String changedBy;

    @Column(length = 500)
    private String note;

    @Column(nullable = false)
    private Instant changedAt;
}
