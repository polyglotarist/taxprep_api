package com.taxprep.api.dto.response;

import java.util.List;

/** An engagement's document checklist and how much of the required part is done (accepted or waived). */
public record ChecklistResponse(
    Long engagementId,
    List<DocumentResponse> items,
    int requiredCount,
    int requiredDone,
    int percentComplete,
    boolean complete) {
}
