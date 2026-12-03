package com.taxprep.api.dto.request;

import com.taxprep.api.enums.LineType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AddInvoiceLineRequest(
    @NotNull @Schema(description = "EXTRA or DISCOUNT", example = "EXTRA") LineType lineType,
    @NotBlank @Size(max = 200) @Schema(example = "Schedule E – rental property") String description,
    @NotNull @Min(1) @Max(100) @Schema(example = "1") Integer quantity,
    @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) @Schema(example = "95.00") BigDecimal unitPrice) {

    @AssertTrue(message = "must be EXTRA or DISCOUNT; the service fee line is added automatically")
    @Schema(hidden = true)
    public boolean isLineType() {
        return lineType != LineType.SERVICE_FEE;
    }
}
