package com.taxprep.api.service.impl;

import com.taxprep.api.dto.request.CreateStaffRequest;
import com.taxprep.api.dto.request.UpdateStaffRequest;
import com.taxprep.api.dto.response.StaffResponse;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.enums.EngagementStatus;
import com.taxprep.api.enums.Role;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.repository.AppUserRepository;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.service.StaffService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StaffServiceImpl implements StaffService {

    private static final Set<Role> STAFF = EnumSet.of(Role.ADMIN, Role.PREPARER, Role.REVIEWER, Role.FRONT_DESK);

    private final AppUserRepository userRepository;
    private final EngagementRepository engagementRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Override
    public List<StaffResponse> list(Role role) {
        Set<Role> roles = role == null ? EnumSet.copyOf(STAFF) : EnumSet.of(role);
        roles.retainAll(STAFF);
        if (roles.isEmpty()) {
            return List.of();
        }
        Map<Long, long[]> load = workload();
        return userRepository.findByRoleInOrderByEmailAsc(roles).stream()
            .map(u -> toResponse(u, load.getOrDefault(u.getId(), new long[2])))
            .toList();
    }

    @Override
    @Transactional
    public StaffResponse create(CreateStaffRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new BusinessRuleException("That email is already used by another login");
        }
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setRole(request.role());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setCapacity(request.role() == Role.PREPARER ? request.capacity() : null);
        AppUser saved = userRepository.save(user);
        log.info("Staff user {} created ({})", saved.getId(), saved.getRole());
        return toResponse(saved, new long[2]);
    }

    @Override
    @Transactional
    public StaffResponse update(Long id, UpdateStaffRequest request, String actorEmail) {
        AppUser user = findStaff(id);
        boolean self = user.getEmail().equalsIgnoreCase(actorEmail);
        long open = openCount(user);

        if (Boolean.FALSE.equals(request.enabled()) && user.isEnabled()) {
            if (self) {
                throw new BusinessRuleException("You cannot disable your own login");
            }
            requireAnotherAdmin(user);
            if (open > 0) {
                throw new BusinessRuleException(user.displayName() + " still has " + open
                    + " open engagement(s); reassign them first");
            }
        }
        if (request.role() != null && request.role() != user.getRole()) {
            if (self) {
                throw new BusinessRuleException("You cannot change your own role");
            }
            requireAnotherAdmin(user);
            if (user.getRole() == Role.PREPARER && open > 0) {
                throw new BusinessRuleException(user.displayName() + " still has " + open
                    + " open engagement(s); reassign them first");
            }
            user.setRole(request.role());
        }
        if (request.fullName() != null) {
            user.setFullName(request.fullName().trim());
        }
        if (request.capacity() != null) {
            user.setCapacity(request.capacity() == 0 ? null : request.capacity());
        }
        if (user.getRole() != Role.PREPARER) {
            user.setCapacity(null);
        }
        if (request.enabled() != null) {
            user.setEnabled(request.enabled());
        }
        log.info("Staff user {} updated", id);
        return toResponse(user, new long[]{open, overdueCount(user)});
    }

    @Override
    @Transactional
    public int reassignAll(Long fromId, Long toId) {
        if (fromId.equals(toId)) {
            throw new BusinessRuleException("Pick a different preparer");
        }
        AppUser from = findStaff(fromId);
        AppUser to = findStaff(toId);
        List<Engagement> open = engagementRepository.findByPreparerIdAndStatusNotIn(from.getId(), EngagementStatus.closed());
        checkCanTakeMore(to, open.size());
        open.forEach(e -> e.setPreparer(to));
        log.info("Reassigned {} engagement(s) from user {} to user {}", open.size(), fromId, toId);
        return open.size();
    }

    @Override
    public void checkCanTakeMore(AppUser preparer, int adding) {
        if (preparer.getRole() != Role.PREPARER || !preparer.isEnabled()) {
            throw new BusinessRuleException(preparer.displayName() + " is not an active preparer");
        }
        Integer capacity = preparer.getCapacity();
        if (capacity != null && openCount(preparer) + adding > capacity) {
            throw new BusinessRuleException(preparer.displayName() + " is at capacity (" + openCount(preparer)
                + " of " + capacity + " open returns)");
        }
    }

    @Override
    public boolean canTakeMore(AppUser preparer, int adding) {
        Integer capacity = preparer.getCapacity();
        return preparer.getRole() == Role.PREPARER && preparer.isEnabled()
            && (capacity == null || openCount(preparer) + adding <= capacity);
    }

    private void requireAnotherAdmin(AppUser user) {
        if (user.getRole() == Role.ADMIN && user.isEnabled()
                && userRepository.findByRoleInOrderByEmailAsc(EnumSet.of(Role.ADMIN)).stream()
                    .filter(AppUser::isEnabled).count() <= 1) {
            throw new BusinessRuleException("The firm needs at least one active admin");
        }
    }

    private long openCount(AppUser user) {
        return engagementRepository.countByPreparerIdAndStatusNotIn(user.getId(), EngagementStatus.closed());
    }

    private long overdueCount(AppUser user) {
        return workload().getOrDefault(user.getId(), new long[2])[1];
    }

    private Map<Long, long[]> workload() {
        Map<Long, long[]> load = new HashMap<>();
        for (Object[] row : engagementRepository.workload(EngagementStatus.closed(), LocalDate.now(clock))) {
            load.put((Long) row[0], new long[]{((Number) row[1]).longValue(), row[2] == null ? 0 : ((Number) row[2]).longValue()});
        }
        return load;
    }

    private AppUser findStaff(Long id) {
        return userRepository.findById(id)
            .filter(u -> STAFF.contains(u.getRole()))
            .orElseThrow(() -> new ResourceNotFoundException("Staff user", id));
    }

    private static StaffResponse toResponse(AppUser u, long[] load) {
        return new StaffResponse(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.isEnabled(), u.getCapacity(),
            load[0], load[1]);
    }
}
