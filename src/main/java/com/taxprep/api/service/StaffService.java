package com.taxprep.api.service;

import com.taxprep.api.dto.request.CreateStaffRequest;
import com.taxprep.api.dto.request.UpdateStaffRequest;
import com.taxprep.api.dto.response.StaffResponse;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.enums.Role;

import java.util.List;

public interface StaffService {
    List<StaffResponse> list(Role role);
    StaffResponse create(CreateStaffRequest request);
    StaffResponse update(Long id, UpdateStaffRequest request, String actorEmail);
    int reassignAll(Long fromId, Long toId);

    /** Throws 409 if the preparer is disabled, not a preparer, or already at capacity. */
    void checkCanTakeMore(AppUser preparer, int adding);

    /** The same check as a yes or no. */
    boolean canTakeMore(AppUser preparer, int adding);
}
