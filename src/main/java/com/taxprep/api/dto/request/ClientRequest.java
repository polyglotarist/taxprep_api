package com.taxprep.api.dto.request;

import com.taxprep.api.enums.ClientType;
import com.taxprep.api.enums.FilingStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ClientRequest(
    @NotNull @Schema(example = "INDIVIDUAL") ClientType clientType,
    @NotBlank @Size(max = 100) @Schema(example = "Maria") String firstName,
    @NotBlank @Size(max = 100) @Schema(example = "Lopez") String lastName,
    @Size(max = 200) @Schema(description = "Required for BUSINESS clients", example = "Lopez Landscaping LLC") String businessName,
    @NotBlank @Email @Size(max = 255) @Schema(example = "maria.lopez@example.com") String email,
    @Size(max = 30) @Schema(example = "+1 239 555 0188") String phone,
    @Size(max = 200) @Schema(example = "412 Palm Ave") String street,
    @Size(max = 100) @Schema(example = "Naples") String city,
    @Pattern(regexp = "[A-Z]{2}", message = "must be a 2-letter state code") @Schema(example = "FL") String state,
    @Pattern(regexp = "\\d{5}(-\\d{4})?", message = "must be a ZIP or ZIP+4") @Schema(example = "34102") String zip,
    @Schema(example = "MARRIED_FILING_JOINTLY") FilingStatus filingStatus,
    @Pattern(regexp = "\\d{4}", message = "must be exactly 4 digits") @Schema(description = "Last 4 digits of the SSN or EIN only. On update, leave it out to keep the digits on file.", example = "4321") String taxIdLast4,
    @Size(max = 1000) @Schema(example = "Prefers email; two dependents") String notes) {

    @AssertTrue(message = "is required for business clients")
    @Schema(hidden = true)
    public boolean isBusinessName() {
        return clientType != ClientType.BUSINESS || (businessName != null && !businessName.isBlank());
    }
}
