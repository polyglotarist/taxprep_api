package com.taxprep.api.dto.request;

import com.taxprep.api.enums.ReviewDecision;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewDocumentRequest(
    @NotNull @Schema(example = "REJECT") ReviewDecision decision,
    @Size(max = 500) @Schema(description = "Required when rejecting", example = "Page 2 is missing") String reason) {

    @AssertTrue(message = "is required when rejecting")
    @Schema(hidden = true)
    public boolean isReason() {
        return decision != ReviewDecision.REJECT || (reason != null && !reason.isBlank());
    }
}
