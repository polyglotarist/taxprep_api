package com.taxprep.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignLetterRequest(
    @NotBlank @Size(max = 200) @Schema(description = "Type your full name to sign", example = "Maria Lopez") String fullName) {
}
