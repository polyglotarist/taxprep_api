package com.taxprep.api.dto.request;

import com.taxprep.api.enums.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecordPaymentRequest(
    @NotNull @DecimalMin(value = "0.01") @Digits(integer = 8, fraction = 2) @Schema(example = "200.00") BigDecimal amount,
    @NotNull @Schema(example = "CARD") PaymentMethod method,
    @Size(max = 30) @Schema(description = "CARD: last 4 digits only. CHECK: check number.", example = "4242") String reference,
    @PastOrPresent @Schema(description = "Defaults to today", example = "2026-02-12") LocalDate receivedOn) {

    /** Never accept a full card number. */
    @AssertTrue(message = "for CARD must be the last 4 digits only")
    @Schema(hidden = true)
    public boolean isReference() {
        return method != PaymentMethod.CARD || reference == null || reference.matches("\\d{4}");
    }
}
