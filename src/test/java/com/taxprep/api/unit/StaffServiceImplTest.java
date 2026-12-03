package com.taxprep.api.unit;

import com.taxprep.api.dto.request.CreateStaffRequest;
import com.taxprep.api.dto.request.UpdateStaffRequest;
import com.taxprep.api.dto.response.StaffResponse;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.enums.Role;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.repository.AppUserRepository;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.service.impl.StaffServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffServiceImplTest {

    @Mock AppUserRepository userRepository;
    @Mock EngagementRepository engagementRepository;
    StaffServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new StaffServiceImpl(userRepository, engagementRepository, new BCryptPasswordEncoder(4),
            Clock.fixed(Instant.parse("2027-03-01T12:00:00Z"), ZoneOffset.UTC));
    }

    static AppUser user(long id, String email, Role role) {
        AppUser u = new AppUser();
        u.setId(id);
        u.setEmail(email);
        u.setRole(role);
        u.setFullName(email.substring(0, email.indexOf('@')));
        return u;
    }

    private void open(long userId, long count) {
        when(engagementRepository.countByPreparerIdAndStatusNotIn(eq(userId), any())).thenReturn(count);
    }

    @Test
    void list_addsWorkloadToEachPerson() {
        AppUser sam = user(2, "sam@taxprep.test", Role.PREPARER);
        AppUser priya = user(3, "priya@taxprep.test", Role.REVIEWER);
        when(userRepository.findByRoleInOrderByEmailAsc(any())).thenReturn(List.of(priya, sam));
        List<Object[]> rows = new ArrayList<>();
        rows.add(new Object[]{2L, 5L, 2L});
        when(engagementRepository.workload(any(), any())).thenReturn(rows);

        List<StaffResponse> staff = service.list(null);

        assertThat(staff).extracting(StaffResponse::openEngagements).containsExactly(0L, 5L);
        assertThat(staff.get(1).overdueEngagements()).isEqualTo(2);
    }

    @Test
    void list_clientRole_isEmpty() {
        assertThat(service.list(Role.CLIENT)).isEmpty();
    }

    @Test
    void create_preparerKeepsCapacity_othersDoNot() {
        when(userRepository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        StaffResponse preparer = service.create(new CreateStaffRequest(" Alex@TaxPrep.test ", " Alex Morgan ", Role.PREPARER, "Welcome2026", 20));
        StaffResponse desk = service.create(new CreateStaffRequest("kim@taxprep.test", "Kim", Role.FRONT_DESK, "Welcome2026", 20));

        assertThat(preparer.email()).isEqualTo("alex@taxprep.test");
        assertThat(preparer.fullName()).isEqualTo("Alex Morgan");
        assertThat(preparer.capacity()).isEqualTo(20);
        assertThat(desk.capacity()).isNull();
    }

    @Test
    void create_duplicateEmail_throws409() {
        when(userRepository.existsByEmail("sam@taxprep.test")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateStaffRequest("sam@taxprep.test", "Sam", Role.PREPARER, "Welcome2026", null)))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void update_disablingAPreparerWithOpenWork_throws409() {
        AppUser sam = user(2, "sam@taxprep.test", Role.PREPARER);
        when(userRepository.findById(2L)).thenReturn(Optional.of(sam));
        open(2, 3);

        assertThatThrownBy(() -> service.update(2L, new UpdateStaffRequest(null, null, null, false), "admin@taxprep.test"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("3 open engagement(s)");
        assertThat(sam.isEnabled()).isTrue();
    }

    @Test
    void update_disablingYourself_throws409() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1, "admin@taxprep.test", Role.ADMIN)));

        assertThatThrownBy(() -> service.update(1L, new UpdateStaffRequest(null, null, null, false), "ADMIN@taxprep.test"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("your own login");
    }

    @Test
    void update_demotingTheLastAdmin_throws409() {
        AppUser admin = user(1, "admin@taxprep.test", Role.ADMIN);
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(userRepository.findByRoleInOrderByEmailAsc(any())).thenReturn(List.of(admin));

        assertThatThrownBy(() -> service.update(1L, new UpdateStaffRequest(null, Role.REVIEWER, null, null), "other@taxprep.test"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("at least one active admin");
    }

    @Test
    void update_changesNameCapacityAndCanClearTheLimit() {
        AppUser sam = user(2, "sam@taxprep.test", Role.PREPARER);
        sam.setCapacity(25);
        when(userRepository.findById(2L)).thenReturn(Optional.of(sam));

        service.update(2L, new UpdateStaffRequest(" Sam R. ", null, 30, null), "admin@taxprep.test");
        assertThat(sam.getFullName()).isEqualTo("Sam R.");
        assertThat(sam.getCapacity()).isEqualTo(30);

        service.update(2L, new UpdateStaffRequest(null, null, 0, null), "admin@taxprep.test");
        assertThat(sam.getCapacity()).isNull();
    }

    @Test
    void update_clientLogin_isNotStaff() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(user(5, "client@taxprep.test", Role.CLIENT)));

        assertThatThrownBy(() -> service.update(5L, new UpdateStaffRequest("x", null, null, null), "admin@taxprep.test"))
            .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void reassignAll_movesOpenWork() {
        AppUser sam = user(2, "sam@taxprep.test", Role.PREPARER);
        AppUser jordan = user(6, "jordan@taxprep.test", Role.PREPARER);
        Engagement a = new Engagement();
        Engagement b = new Engagement();
        a.setPreparer(sam);
        b.setPreparer(sam);
        when(userRepository.findById(2L)).thenReturn(Optional.of(sam));
        when(userRepository.findById(6L)).thenReturn(Optional.of(jordan));
        when(engagementRepository.findByPreparerIdAndStatusNotIn(eq(2L), any())).thenReturn(List.of(a, b));

        assertThat(service.reassignAll(2L, 6L)).isEqualTo(2);
        assertThat(a.getPreparer()).isSameAs(jordan);
        assertThat(b.getPreparer()).isSameAs(jordan);
    }

    @Test
    void reassignAll_overTheTargetsCapacity_throws409() {
        AppUser sam = user(2, "sam@taxprep.test", Role.PREPARER);
        AppUser jordan = user(6, "jordan@taxprep.test", Role.PREPARER);
        jordan.setCapacity(3);
        when(userRepository.findById(2L)).thenReturn(Optional.of(sam));
        when(userRepository.findById(6L)).thenReturn(Optional.of(jordan));
        when(engagementRepository.findByPreparerIdAndStatusNotIn(eq(2L), any())).thenReturn(List.of(new Engagement(), new Engagement()));
        open(6, 2);

        assertThatThrownBy(() -> service.reassignAll(2L, 6L))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("at capacity (2 of 3");
    }

    @Test
    void reassignAll_toSamePerson_throws409() {
        assertThatThrownBy(() -> service.reassignAll(2L, 2L)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void checkCanTakeMore_rejectsDisabledOrNonPreparers() {
        AppUser reviewer = user(3, "priya@taxprep.test", Role.REVIEWER);
        AppUser disabled = user(4, "old@taxprep.test", Role.PREPARER);
        disabled.setEnabled(false);

        assertThatThrownBy(() -> service.checkCanTakeMore(reviewer, 1)).hasMessageContaining("not an active preparer");
        assertThatThrownBy(() -> service.checkCanTakeMore(disabled, 1)).hasMessageContaining("not an active preparer");
    }

    @Test
    void checkCanTakeMore_withoutALimit_alwaysFits() {
        AppUser sam = user(2, "sam@taxprep.test", Role.PREPARER);

        service.checkCanTakeMore(sam, 1);   // no capacity: the open count isn't even queried
    }
}
