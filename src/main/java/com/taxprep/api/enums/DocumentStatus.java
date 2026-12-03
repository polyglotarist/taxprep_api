package com.taxprep.api.enums;

/**
 * REQUESTED → RECEIVED (file uploaded) → ACCEPTED, or REJECTED with a reason → RECEIVED again on re-upload.
 * WAIVED: staff decided it isn't needed this year (e.g. no mortgage, so no 1098).
 */
public enum DocumentStatus {
    REQUESTED, RECEIVED, ACCEPTED, REJECTED, WAIVED;

    /** Counts toward "complete" on the checklist. */
    public boolean isDone() {
        return this == ACCEPTED || this == WAIVED;
    }

    public boolean acceptsUpload() {
        return this == REQUESTED || this == REJECTED;
    }
}
