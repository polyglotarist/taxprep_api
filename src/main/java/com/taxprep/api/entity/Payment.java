package com.taxprep.api.entity;

import com.taxprep.api.enums.PaymentMethod;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** A payment that was received elsewhere and is recorded here. Nothing is charged by this app. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "payment")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id")
    private Invoice invoice;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PaymentMethod method;

    /** Card: last 4 digits only. Check: check number. ACH: trace id. */
    @Column(length = 30)
    private String reference;

    @Column(nullable = false)
    private LocalDate receivedOn;

    @Column(nullable = false)
    private String recordedBy;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
