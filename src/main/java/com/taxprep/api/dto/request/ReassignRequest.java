package com.taxprep.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record ReassignRequest(@NotNull @Schema(example = "6") Long toPreparerId) {
}
