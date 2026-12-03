package com.taxprep.api.dto.response;

import com.taxprep.api.enums.AppointmentStatus;

import java.time.Instant;

public record AppointmentResponse(
    Long id, Long clientId, String clientName, Long preparerId, String preparerName,
    Long engagementId, String engagementLabel, Instant startsAt, Instant endsAt, String topic,
    AppointmentStatus status, String bookedBy) {
}
