package com.taxprep.api.enums;

import java.util.EnumSet;
import java.util.Set;

/**
 * NEW (client asked) → QUOTED (firm sent a price) → ACCEPTED (engagement opened) or DECLINED by the client.
 * CLOSED: the firm can't take the work. A QUOTED request can be quoted again, for example after it expired.
 */
public enum EstimateStatus {
    NEW, QUOTED, ACCEPTED, DECLINED, CLOSED;

    public static Set<EstimateStatus> open() {
        return EnumSet.of(NEW, QUOTED);
    }

    public boolean isOpen() {
        return open().contains(this);
    }
}
