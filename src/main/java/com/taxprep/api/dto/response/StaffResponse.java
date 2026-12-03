package com.taxprep.api.dto.response;

import com.taxprep.api.enums.Role;

public record StaffResponse(
    Long id,
    String email,
    String fullName,
    Role role,
    boolean enabled,
    Integer capacity,
    /** Engagements assigned to this person that are not filed, accepted or canceled. */
    long openEngagements,
    long overdueEngagements) {
}
