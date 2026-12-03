package com.taxprep.api.dto.response;

import com.taxprep.api.enums.EngagementStatus;

import java.time.Instant;

public record StatusChangeResponse(
    EngagementStatus fromStatus,
    EngagementStatus toStatus,
    String changedBy,
    String note,
    Instant changedAt) {
}
