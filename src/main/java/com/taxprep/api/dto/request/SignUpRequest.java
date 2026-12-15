package com.taxprep.api.dto.request;

import com.taxprep.api.enums.ClientType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** A new client creating their own account from the public site. No tax ids: the firm asks for those later. */
public record SignUpRequest(
    @NotNull @Schema(example = "INDIVIDUAL") ClientType clientType,
    @NotBlank @Size(max = 100) @Schema(example = "Nina") String firstName,
    @NotBlank @Size(max = 100) @Schema(example = "Brooks") String lastName,
    @Size(max = 200) @Schema(description = "Required for BUSINESS clients") String businessName,
    @NotBlank @Email @Size(max = 255) @Schema(example = "nina.brooks@example.com") String email,
    @Size(max = 30) @Schema(example = "+1 239 555 0142") String phone,
    @NotBlank @Size(min = 8, max = 72)
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "must contain a letter and a digit")
    @Schema(example = "Welcome2026") String password) {

    @AssertTrue(message = "is required for business clients")
    @Schema(hidden = true)
    public boolean isBusinessName() {
        return clientType != ClientType.BUSINESS || (businessName != null && !businessName.isBlank());
    }
}
