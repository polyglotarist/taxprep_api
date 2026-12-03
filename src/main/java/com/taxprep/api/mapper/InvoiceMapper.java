package com.taxprep.api.mapper;

import com.taxprep.api.dto.response.InvoiceResponse;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.Invoice;
import com.taxprep.api.entity.InvoiceLine;
import com.taxprep.api.entity.Payment;
import com.taxprep.api.enums.InvoiceStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/** Hand-written because every total is calculated and "overdue" depends on today's date. */
@Component
public class InvoiceMapper {

    public InvoiceResponse toResponse(Invoice invoice, LocalDate today) {
        Engagement e = invoice.getEngagement();
        boolean overdue = invoice.getStatus() == InvoiceStatus.ISSUED
            && invoice.getDueOn() != null && invoice.getDueOn().isBefore(today);
        return new InvoiceResponse(
            invoice.getId(), invoice.getInvoiceNumber(), e.getId(), e.getClient().getId(),
            e.getClient().displayName(), e.getService().getCode(), e.getTaxYear(), invoice.getStatus(),
            invoice.getIssuedOn(), invoice.getDueOn(), overdue,
            invoice.getLines().stream().map(InvoiceMapper::line).toList(),
            invoice.getPayments().stream().map(InvoiceMapper::payment).toList(),
            money(invoice.subtotal()), money(invoice.discountTotal()), money(invoice.total()), money(invoice.amountPaid()),
            money(invoice.balance()),
            invoice.getNotes());
    }

    /** Money always leaves the API with exactly 2 decimals. */
    static BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private static InvoiceResponse.Line line(InvoiceLine l) {
        return new InvoiceResponse.Line(l.getId(), l.getLineType(), l.getDescription(), l.getQuantity(),
            money(l.getUnitPrice()), money(l.amount()));
    }

    private static InvoiceResponse.PaymentLine payment(Payment p) {
        return new InvoiceResponse.PaymentLine(p.getId(), money(p.getAmount()), p.getMethod(), p.getReference(),
            p.getReceivedOn(), p.getRecordedBy());
    }
}
