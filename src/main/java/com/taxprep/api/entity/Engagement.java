package com.taxprep.api.entity;

import com.taxprep.api.enums.EngagementStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** One piece of work: a service for a client for one tax year. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "engagement")
public class Engagement extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id")
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tax_service_id")
    private TaxService service;

    @Column(nullable = false)
    private Short taxYear;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "preparer_id")
    private AppUser preparer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EngagementStatus status;

    @Column(nullable = false)
    private boolean extensionFiled;

    private LocalDate dueDate;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal quotedFee;

    @Column(length = 1000)
    private String notes;

    private Instant signedAt;

    private Instant filedAt;

    /** What the finished return says: positive = refund, negative = tax owed. */
    @Column(precision = 12, scale = 2)
    private BigDecimal resultAmount;

    /** When the client approved the finished return (Form 8879 in real life), and which login recorded it. */
    private Instant returnSignedAt;

    private String returnSignedBy;

    /** For an extension engagement (Form 4868 / 7004): the return it extends. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "extends_engagement_id")
    private Engagement extendsEngagement;
}
