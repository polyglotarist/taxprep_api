package com.taxprep.api.dto.response;

import com.taxprep.api.enums.InvoiceStatus;
import com.taxprep.api.enums.LineType;
import com.taxprep.api.enums.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record InvoiceResponse(
    Long id,
    String invoiceNumber,
    Long engagementId,
    Long clientId,
    String clientName,
    String serviceCode,
    Short taxYear,
    InvoiceStatus status,
    LocalDate issuedOn,
    LocalDate dueOn,
    boolean overdue,
    List<Line> lines,
    List<PaymentLine> payments,
    BigDecimal subtotal,
    BigDecimal discountTotal,
    BigDecimal total,
    BigDecimal amountPaid,
    BigDecimal balance,
    String notes) {

    public record Line(Long id, LineType lineType, String description, int quantity, BigDecimal unitPrice,
                       BigDecimal amount) {
    }

    public record PaymentLine(Long id, BigDecimal amount, PaymentMethod method, String reference,
                              LocalDate receivedOn, String recordedBy) {
    }
}
