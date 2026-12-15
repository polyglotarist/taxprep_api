package com.taxprep.api.entity;

import com.taxprep.api.enums.EstimateStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** A client asking "what would this cost?", and the firm's answer. Accepting it opens the engagement. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "estimate_request")
public class EstimateRequest extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id")
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tax_service_id")
    private TaxService service;

    @Column(nullable = false)
    private Short taxYear;

    /** The client's own words about their situation. */
    @Column(length = 800)
    private String details;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EstimateStatus status;

    @Column(precision = 10, scale = 2)
    private BigDecimal quotedFee;

    /** What the firm wrote back, with the price or with the reason it can't help. The client sees it. */
    @Column(length = 800)
    private String reply;

    /** Who will do the work if the client accepts; optional. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "preparer_id")
    private AppUser preparer;

    private String quotedBy;

    private Instant quotedAt;

    private LocalDate validUntil;

    private Instant decidedAt;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "engagement_id")
    private Engagement engagement;
}
