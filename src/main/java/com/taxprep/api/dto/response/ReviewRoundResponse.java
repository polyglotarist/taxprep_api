package com.taxprep.api.dto.response;

import com.taxprep.api.enums.ReviewOutcome;

import java.time.Instant;

public record ReviewRoundResponse(
    Long id, Long engagementId, int round, String submittedBy, Instant submittedAt,
    ReviewOutcome decision, String reviewedBy, String comments, Instant decidedAt) {
}
