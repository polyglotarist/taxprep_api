package com.taxprep.api.enums;

import java.util.EnumSet;
import java.util.Set;

/**
 * Where a return is in its life cycle, and which moves are allowed from each status.
 * <pre>
 * DRAFT → LETTER_SENT → SIGNED → AWAITING_DOCS → IN_PREP → IN_REVIEW → READY_TO_FILE → FILED → ACCEPTED
 *                                     ↑______________|  ↑_______|                         ↓
 *                                                     ↑______________________________ REJECTED
 * READY_TO_FILE waits for the client to sign the return; it goes back to IN_PREP if they want a change.
 * Any status before READY_TO_FILE can go to CANCELED.
 * </pre>
 */
public enum EngagementStatus {
    DRAFT, LETTER_SENT, SIGNED, AWAITING_DOCS, IN_PREP, IN_REVIEW, READY_TO_FILE, FILED, ACCEPTED, REJECTED, CANCELED;

    public Set<EngagementStatus> next() {
        return switch (this) {
            case DRAFT -> EnumSet.of(LETTER_SENT, CANCELED);
            case LETTER_SENT -> EnumSet.of(SIGNED, CANCELED);
            case SIGNED -> EnumSet.of(AWAITING_DOCS, CANCELED);
            case AWAITING_DOCS -> EnumSet.of(IN_PREP, CANCELED);
            case IN_PREP -> EnumSet.of(IN_REVIEW, AWAITING_DOCS, CANCELED);
            case IN_REVIEW -> EnumSet.of(READY_TO_FILE, IN_PREP, CANCELED);
            case READY_TO_FILE -> EnumSet.of(FILED, IN_PREP);
            case FILED -> EnumSet.of(ACCEPTED, REJECTED);
            case REJECTED -> EnumSet.of(IN_PREP);
            case ACCEPTED, CANCELED -> EnumSet.noneOf(EngagementStatus.class);
        };
    }

    public boolean canMoveTo(EngagementStatus target) {
        return next().contains(target);
    }

    /** Once the return is with the IRS (or the job is over) the due date no longer matters. */
    public boolean isClosedForFiling() {
        return closed().contains(this);
    }

    /** Statuses that no longer count as open work for a preparer. */
    public static Set<EngagementStatus> closed() {
        return EnumSet.of(FILED, ACCEPTED, CANCELED);
    }
}
