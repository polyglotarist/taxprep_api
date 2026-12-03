package com.taxprep.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record BookAppointmentRequest(
    @NotNull @Schema(example = "1") Long clientId,
    @NotNull @Schema(example = "2") Long preparerId,
    @Schema(description = "Optional: the return this is about (must belong to the client)", example = "4") Long engagementId,
    @NotNull @Schema(example = "2027-02-03T15:00:00Z") Instant startsAt,
    @NotNull @Schema(description = "15 to 120, in steps of 15", example = "30") Integer minutes,
    @NotBlank @Size(max = 200) @Schema(example = "Go over the draft return") String topic) {
}
