package com.taxprep.api.dto.response;

import java.time.Instant;

/** A thread with unread messages from the client. */
public record InboxItem(
    Long engagementId, String clientName, String serviceCode, Short taxYear, String preparerName,
    long unread, Instant lastMessageAt) {
}
