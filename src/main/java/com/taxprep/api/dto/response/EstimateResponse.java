package com.taxprep.api.dto.response;

import com.taxprep.api.enums.EstimateStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** The staff view of a client's request for a price. */
public record EstimateResponse(
    Long id, Long clientId, String clientName, String clientEmail, String clientPhone,
    Long serviceId, String serviceCode, String serviceName, BigDecimal baseFee, Short taxYear, String details,
    EstimateStatus status, BigDecimal quotedFee, String reply, Long preparerId, String preparerName,
    LocalDate validUntil, boolean expired, Instant requestedAt, Long engagementId) {
}
