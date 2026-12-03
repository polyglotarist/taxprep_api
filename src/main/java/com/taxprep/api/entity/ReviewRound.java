package com.taxprep.api.entity;

import com.taxprep.api.enums.ReviewOutcome;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** One submission of a return for review and, once decided, the reviewer's verdict. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "review_round")
public class ReviewRound {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "engagement_id")
    private Engagement engagement;

    @Column(nullable = false)
    private int round;

    @Column(nullable = false)
    private String submittedBy;

    @Column(nullable = false)
    private Instant submittedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", length = 10)
    private ReviewOutcome decision;

    private String reviewedBy;

    @Column(length = 2000)
    private String comments;

    private Instant decidedAt;
}
