package com.taxprep.api.dto.request;

import com.taxprep.api.enums.EngagementStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChangeEngagementStatusRequest(
    @NotNull @Schema(example = "LETTER_SENT") EngagementStatus status,
    @Size(max = 500) @Schema(example = "Engagement letter emailed") String note) {
}
