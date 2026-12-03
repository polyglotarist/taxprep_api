package com.taxprep.api.enums;

/** DRAFT (lines can change) → ISSUED (sent to the client) → PAID. DRAFT or unpaid ISSUED can be VOID. */
public enum InvoiceStatus {
    DRAFT, ISSUED, PAID, VOID
}
