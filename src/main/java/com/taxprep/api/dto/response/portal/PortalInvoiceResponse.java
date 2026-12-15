package com.taxprep.api.dto.response.portal;

import com.taxprep.api.enums.InvoiceStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Issued or paid invoices only; drafts and voided ones are never shown to the client. */
public record PortalInvoiceResponse(
    Long id, Long engagementId, String invoiceNumber, String serviceCode, Short taxYear, InvoiceStatus status,
    LocalDate issuedOn, LocalDate dueOn, boolean overdue, List<Line> lines,
    BigDecimal total, BigDecimal amountPaid, BigDecimal balance,
    /** The latest payment, for the receipt: the day, and "Card ending 4242" or the like. */
    LocalDate paidOn, String paidWith) {

    public record Line(String description, int quantity, BigDecimal amount) {
    }
}
