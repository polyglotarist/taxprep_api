package com.taxprep.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RequestEstimateRequest(
    @NotNull @Schema(example = "1") Long serviceId,
    @NotNull @Min(2000) @Max(2100) @Schema(example = "2025") Short taxYear,
    @Size(max = 800) @Schema(example = "One W-2 job and a rental property") String details) {
}
