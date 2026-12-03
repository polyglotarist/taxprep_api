package com.taxprep.api.dto.request;

import com.taxprep.api.enums.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/** Partial update: only the fields that are sent change. capacity 0 clears the limit. */
public record UpdateStaffRequest(
    @Size(min = 1, max = 100) @Schema(example = "Alex Morgan") String fullName,
    @Schema(example = "REVIEWER") Role role,
    @Min(0) @Max(500) @Schema(description = "0 = no limit", example = "30") Integer capacity,
    @Schema(example = "false") Boolean enabled) {

    @AssertTrue(message = "must be a staff role")
    @Schema(hidden = true)
    public boolean isRole() {
        return role != Role.CLIENT;
    }
}
