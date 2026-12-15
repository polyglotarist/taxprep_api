package com.taxprep.api.dto.response.portal;

import com.taxprep.api.enums.EstimateStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** The client's own request and the firm's answer. No staff emails. */
public record PortalEstimateResponse(
    Long id, String serviceCode, String serviceName, BigDecimal startingFee, Short taxYear, String details,
    EstimateStatus status, BigDecimal quotedFee, String reply, String preparerName,
    LocalDate validUntil, boolean expired, Instant requestedAt, Long engagementId) {
}
