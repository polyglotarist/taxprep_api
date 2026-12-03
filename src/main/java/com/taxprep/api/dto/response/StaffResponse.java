package com.taxprep.api.dto.response;

import com.taxprep.api.enums.Role;

public record StaffResponse(Long id, String email, Role role, boolean enabled) {
}
