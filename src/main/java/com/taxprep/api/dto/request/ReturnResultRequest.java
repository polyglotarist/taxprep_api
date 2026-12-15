package com.taxprep.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record ReturnResultRequest(
    @NotNull @Digits(integer = 10, fraction = 2)
    @Schema(description = "Positive: refund. Negative: tax owed. 0: neither.", example = "1840.00") BigDecimal amount) {
}
