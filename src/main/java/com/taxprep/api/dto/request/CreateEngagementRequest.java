package com.taxprep.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateEngagementRequest(
    @NotNull @Schema(example = "1") Long clientId,
    @NotNull @Schema(example = "1") Long serviceId,
    @NotNull @Min(2000) @Max(2100) @Schema(example = "2025") Short taxYear,
    @Schema(description = "A user with the PREPARER role; can be assigned later", example = "2") Long preparerId,
    @Size(max = 1000) @Schema(example = "Returning client; new rental property this year") String notes) {
}
