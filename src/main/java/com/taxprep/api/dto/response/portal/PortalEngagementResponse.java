package com.taxprep.api.dto.response.portal;

import com.taxprep.api.enums.EngagementStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A client's view of one return: no internal notes, no staff emails. */
public record PortalEngagementResponse(
    Long id, String serviceCode, String serviceName, Short taxYear, EngagementStatus status,
    LocalDate dueDate, boolean extensionFiled, BigDecimal quotedFee,
    int documentsRequired, int documentsDone,
    /** Required documents the client still has to upload (requested, or rejected and needed again). */
    int documentsNeededFromYou,
    /** Messages from the firm the client hasn't opened yet. */
    long unreadMessages) {
}
