package com.taxprep.api.controller;

import com.taxprep.api.dto.request.CreateStaffRequest;
import com.taxprep.api.dto.request.ReassignRequest;
import com.taxprep.api.dto.request.UpdateStaffRequest;
import com.taxprep.api.dto.response.StaffResponse;
import com.taxprep.api.enums.Role;
import com.taxprep.api.service.StaffService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/staff")
@RequiredArgsConstructor
@Tag(name = "Staff", description = "Staff logins, capacity and workload")
@PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER','REVIEWER')")
public class StaffController {

    private final StaffService staffService;

    @GetMapping
    @Operation(summary = "List staff with their open and overdue engagements; client logins are never listed")
    public List<StaffResponse> list(@RequestParam(required = false) Role role) {
        return staffService.list(role);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Add a staff login")
    public ResponseEntity<StaffResponse> create(@Valid @RequestBody CreateStaffRequest request) {
        StaffResponse created = staffService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/staff/" + created.id())).body(created);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Change name, role, capacity or turn a login on/off")
    public StaffResponse update(@PathVariable Long id, @Valid @RequestBody UpdateStaffRequest request,
                                @Parameter(hidden = true) Authentication auth) {
        return staffService.update(id, request, auth.getName());
    }

    @PostMapping("/{id}/reassign")
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK')")
    @Operation(summary = "Move all of this preparer's open engagements to another preparer")
    public Map<String, Integer> reassign(@PathVariable Long id, @Valid @RequestBody ReassignRequest request) {
        return Map.of("moved", staffService.reassignAll(id, request.toPreparerId()));
    }
}
