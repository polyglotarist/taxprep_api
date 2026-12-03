package com.taxprep.api.dto.request;

import com.taxprep.api.enums.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateStaffRequest(
    @NotBlank @Email @Size(max = 255) @Schema(example = "alex.morgan@taxprep.test") String email,
    @NotBlank @Size(max = 100) @Schema(example = "Alex Morgan") String fullName,
    @NotNull @Schema(example = "PREPARER") Role role,
    @NotBlank @Size(min = 8, max = 72)
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "must contain a letter and a digit")
    @Schema(example = "Welcome2026") String password,
    @Min(1) @Max(500) @Schema(description = "Most open returns (preparers)", example = "25") Integer capacity) {

    @AssertTrue(message = "must be a staff role; clients get access from their client page")
    @Schema(hidden = true)
    public boolean isRole() {
        return role != Role.CLIENT;
    }
}
