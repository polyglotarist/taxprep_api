package com.taxprep.api.dto.response.portal;

import com.taxprep.api.enums.AppointmentStatus;

import java.time.Instant;

/** The client's view: who, when, what about. No staff emails. */
public record PortalAppointmentResponse(
    Long id, String preparerName, String engagementLabel, Instant startsAt, Instant endsAt, String topic,
    AppointmentStatus status) {
}
