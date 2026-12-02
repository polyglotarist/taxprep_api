package com.taxprep.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

import java.math.BigDecimal;

/** Partial update: only the fields that are sent are changed. */
public record UpdateTaxServiceRequest(
        @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) @Schema(example = "295.00") BigDecimal baseFee,
        @DecimalMin(value = "0.0", inclusive = false) @Digits(integer = 4, fraction = 1) @Schema(example = "2.5") BigDecimal estimatedHours,
        @Schema(example = "true") Boolean active) {
}
