package com.taxprep.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MessageRequest(
    @NotBlank @Size(max = 4000) @Schema(example = "Hi Maria, could you also send the 1098 from your new mortgage?") String body) {
}
