package com.taxprep.api.dto.response;

import java.time.Instant;

/** senderEmail is left out for the client's view of staff messages. */
public record MessageResponse(
    Long id, Long engagementId, boolean fromClient, String senderName, String senderEmail,
    String body, Instant sentAt, Instant readAt) {
}
