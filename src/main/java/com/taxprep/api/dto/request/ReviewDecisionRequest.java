package com.taxprep.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record ReviewDecisionRequest(
    @Size(max = 2000) @Schema(description = "Required when sending back", example = "Schedule E depreciation uses the wrong placed-in-service date") String comments) {
}
