package com.taxprep.api.dto.response;

import java.time.Instant;
import java.time.LocalDate;

/** A return waiting for a reviewer. */
public record ReviewQueueItem(
    Long engagementId, String clientName, String serviceCode, Short taxYear, LocalDate dueDate,
    String preparerName, int round, String submittedBy, Instant submittedAt) {
}
