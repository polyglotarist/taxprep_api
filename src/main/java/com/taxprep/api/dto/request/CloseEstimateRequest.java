package com.taxprep.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CloseEstimateRequest(
    @NotBlank @Size(max = 800) @Schema(example = "We don't prepare returns for non-US businesses") String reason) {
}
