package com.taxprep.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** A client books with the preparer of one of their returns: 30 or 60 minutes. */
public record PortalBookingRequest(
    @NotNull @Schema(example = "2027-02-03T15:00:00Z") Instant startsAt,
    @NotNull @Schema(example = "30") Integer minutes,
    @NotBlank @Size(max = 200) @Schema(example = "Questions about my rental property") String topic) {
}
