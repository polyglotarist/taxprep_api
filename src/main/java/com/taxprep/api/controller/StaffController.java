package com.taxprep.api.controller;

import com.taxprep.api.dto.response.StaffResponse;
import com.taxprep.api.enums.Role;
import com.taxprep.api.repository.AppUserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Read-only staff list (e.g. preparers for the assign dropdown). Managing staff comes in Step 13. */
@RestController
@RequestMapping("/api/v1/staff")
@RequiredArgsConstructor
@Tag(name = "Staff")
@PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER','REVIEWER')")
public class StaffController {

    private static final Set<Role> STAFF = EnumSet.of(Role.ADMIN, Role.PREPARER, Role.REVIEWER, Role.FRONT_DESK);

    private final AppUserRepository userRepository;

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "List staff users, optionally one role; client logins are never listed")
    public List<StaffResponse> list(@RequestParam(required = false) Role role) {
        Set<Role> roles = role == null ? STAFF : EnumSet.of(role);
        roles.retainAll(STAFF);
        if (roles.isEmpty()) {
            return List.of();
        }
        return userRepository.findByRoleInOrderByEmailAsc(roles).stream()
            .map(u -> new StaffResponse(u.getId(), u.getEmail(), u.getRole(), u.isEnabled()))
            .toList();
    }
}
