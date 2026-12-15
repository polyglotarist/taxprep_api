package com.taxprep.api.dto.request;

import com.taxprep.api.enums.TestCard;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** There is deliberately no card number field: only built-in test cards can be used. */
public record PayInvoiceRequest(@NotNull @Schema(example = "VISA_4242") TestCard card) {
}
