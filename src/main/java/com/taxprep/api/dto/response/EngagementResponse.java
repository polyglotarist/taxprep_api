package com.taxprep.api.dto.response;

import com.taxprep.api.enums.EngagementStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

public record EngagementResponse(
    Long id,
    Long clientId,
    String clientName,
    Long serviceId,
    String serviceCode,
    String serviceName,
    Short taxYear,
    Long preparerId,
    String preparerEmail,
    String preparerName,
    EngagementStatus status,
    Set<EngagementStatus> allowedNextStatuses,
    boolean extensionFiled,
    LocalDate dueDate,
    BigDecimal quotedFee,
    String notes,
    Instant signedAt,
    Instant filedAt,
    Instant createdAt,
    /** The deadline without any extension. */
    LocalDate originalDueDate,
    /** For an extension engagement: the return it extends. */
    Long extendsEngagementId,
    String extendsLabel,
    /** For a return: its live extension engagement, if any. */
    Long extensionEngagementId,
    String extensionLabel,
    /** What the return says: positive = refund, negative = tax owed; null until the preparer enters it. */
    BigDecimal resultAmount,
    /** Whether the client must approve this return before it can be filed. */
    boolean needsReturnSignature,
    Instant returnSignedAt,
    String returnSignedBy) {
}
