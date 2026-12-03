package com.taxprep.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Staff set the client's login email and a first password and hand them over in person or by phone. */
public record PortalAccessRequest(
    @NotBlank @Email @Size(max = 255) @Schema(example = "maria.lopez@example.com") String email,
    @NotBlank @Size(min = 8, max = 72)
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "must contain a letter and a digit")
    @Schema(example = "Welcome2026") String password) {
}
