package com.taxprep.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateInvoiceRequest(
    @NotNull @Schema(example = "1") Long engagementId,
    @Size(max = 500) @Schema(example = "Thank you for your business") String notes) {
}
