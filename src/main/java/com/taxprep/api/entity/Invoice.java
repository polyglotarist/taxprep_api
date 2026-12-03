package com.taxprep.api.entity;

import com.taxprep.api.enums.InvoiceStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "invoice")
public class Invoice extends BaseEntity {

    @Column(nullable = false, unique = true, length = 20)
    private String invoiceNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "engagement_id")
    private Engagement engagement;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private InvoiceStatus status;

    private LocalDate issuedOn;

    private LocalDate dueOn;

    @Column(length = 500)
    private String notes;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<InvoiceLine> lines = new ArrayList<>();

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL)
    @OrderBy("id")
    private List<Payment> payments = new ArrayList<>();

    public void addLine(InvoiceLine line) {
        line.setInvoice(this);
        lines.add(line);
    }

    public void addPayment(Payment payment) {
        payment.setInvoice(this);
        payments.add(payment);
    }

    public BigDecimal subtotal() {
        return lines.stream().map(InvoiceLine::amount).filter(a -> a.signum() > 0)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal discountTotal() {
        return lines.stream().map(InvoiceLine::amount).filter(a -> a.signum() < 0)
            .reduce(BigDecimal.ZERO, BigDecimal::add).negate();
    }

    public BigDecimal total() {
        return subtotal().subtract(discountTotal());
    }

    public BigDecimal amountPaid() {
        return payments.stream().map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal balance() {
        return total().subtract(amountPaid());
    }
}
