package com.taxprep.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateTaxServiceRequest(
        @NotBlank @Size(max = 20) @Schema(example = "1041") String code,
        @NotBlank @Size(max = 100) @Schema(example = "Trust and Estate Return (Form 1041)") String name,
        @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) @Schema(example = "850.00") BigDecimal baseFee,
        @NotNull @DecimalMin(value = "0.0", inclusive = false) @Digits(integer = 4, fraction = 1) @Schema(example = "6.0") BigDecimal estimatedHours,
        @Size(max = 500) @Schema(example = "Fiduciary income tax return for a trust or estate") String description,
        @NotNull @Schema(example = "2") Long categoryId) {
}
