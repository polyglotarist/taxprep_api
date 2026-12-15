package com.taxprep.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record QuoteEstimateRequest(
    @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) @Schema(example = "370.00") BigDecimal fee,
    @Schema(description = "Who will do the work; can be assigned later", example = "2") Long preparerId,
    @Size(max = 800) @Schema(example = "Includes one rental property (Schedule E)") String message) {
}
