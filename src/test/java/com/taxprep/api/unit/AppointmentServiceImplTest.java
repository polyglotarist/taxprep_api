package com.taxprep.api.unit;

import com.taxprep.api.dto.request.BookAppointmentRequest;
import com.taxprep.api.dto.response.AppointmentResponse;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.Appointment;
import com.taxprep.api.entity.Client;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.TaxService;
import com.taxprep.api.enums.AppointmentStatus;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.enums.Role;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.repository.AppUserRepository;
import com.taxprep.api.repository.AppointmentRepository;
import com.taxprep.api.repository.ClientRepository;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.service.FirmHours;
import com.taxprep.api.service.impl.AppointmentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceImplTest {

    /** Thursday Dec 3, 2026, 9:00 AM in New York. */
    static final Instant NOW = Instant.parse("2026-12-03T14:00:00Z");
    static final ZoneId NY = ZoneId.of("America/New_York");

    @Mock AppointmentRepository appointmentRepository;
    @Mock ClientRepository clientRepository;
    @Mock AppUserRepository userRepository;
    @Mock EngagementRepository engagementRepository;
    AppointmentServiceImpl service;
    Client maria;
    AppUser sam;

    @BeforeEach
    void setUp() {
        service = new AppointmentServiceImpl(appointmentRepository, clientRepository, userRepository, engagementRepository,
            new FirmHours("America/New_York"), Clock.fixed(NOW, ZoneOffset.UTC));
        maria = new Client();
        maria.setId(1L);
        maria.setClientType(ClientType.INDIVIDUAL);
        maria.setFirstName("Maria");
        maria.setLastName("Lopez");
        sam = new AppUser();
        sam.setId(2L);
        sam.setEmail("preparer@taxprep.test");
        sam.setFullName("Sam Rivera");
        sam.setRole(Role.PREPARER);
    }

    static Instant ny(String local) {
        return java.time.LocalDateTime.parse(local).atZone(NY).toInstant();
    }

    private void clientAndPreparerExist() {
        when(clientRepository.findById(1L)).thenReturn(Optional.of(maria));
        when(userRepository.findById(2L)).thenReturn(Optional.of(sam));
    }

    private BookAppointmentRequest at(String local, int minutes) {
        return new BookAppointmentRequest(1L, 2L, null, ny(local), minutes, " Review the draft ");
    }

    private Appointment existing(String startLocal, int minutes) {
        Appointment a = new Appointment();
        a.setStartsAt(ny(startLocal));
        a.setEndsAt(ny(startLocal).plusSeconds(minutes * 60L));
        return a;
    }

    @Test
    void book_validSlot_isSavedAndFlushed() {
        clientAndPreparerExist();
        when(appointmentRepository.saveAndFlush(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponse booked = service.book(at("2026-12-04T10:00", 30), "fd");

        assertThat(booked.status()).isEqualTo(AppointmentStatus.BOOKED);
        assertThat(booked.endsAt()).isEqualTo(ny("2026-12-04T10:30"));
        assertThat(booked.topic()).isEqualTo("Review the draft");
        assertThat(booked.preparerName()).isEqualTo("Sam Rivera");
        assertThat(booked.bookedBy()).isEqualTo("fd");
    }

    @Test
    void book_overlap_throws409WithTheLocalTime() {
        clientAndPreparerExist();
        when(appointmentRepository.overlapping(anyLong(), any(), any())).thenReturn(List.of(existing("2026-12-04T10:00", 30)));

        assertThatThrownBy(() -> service.book(at("2026-12-04T10:15", 30), "fd"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessage("Sam Rivera already has an appointment at Fri Dec 4, 10:15 AM");
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void book_outsideOfficeHours_throws409() {
        clientAndPreparerExist();

        for (String bad : List.of("2026-12-05T10:00", "2026-12-04T08:45", "2026-12-04T16:45")) {
            assertThatThrownBy(() -> service.book(at(bad, 30), "fd"))
                .as(bad).isInstanceOf(BusinessRuleException.class).hasMessageContaining("Monday to Friday");
        }
    }

    @Test
    void book_endingExactlyAtFive_isFine() {
        clientAndPreparerExist();
        when(appointmentRepository.saveAndFlush(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.book(at("2026-12-04T16:00", 60), "fd").status()).isEqualTo(AppointmentStatus.BOOKED);
    }

    @Test
    void book_oddLengthsAndStarts_throw409() {
        clientAndPreparerExist();

        assertThatThrownBy(() -> service.book(at("2026-12-04T10:00", 20), "fd")).hasMessageContaining("steps of 15");
        assertThatThrownBy(() -> service.book(at("2026-12-04T10:00", 150), "fd")).hasMessageContaining("15 to 120");
        assertThatThrownBy(() -> service.book(at("2026-12-04T10:10", 30), "fd")).hasMessageContaining(":15, :30 or :45");
    }

    @Test
    void book_pastOrTooFarAhead_throws409() {
        clientAndPreparerExist();

        assertThatThrownBy(() -> service.book(at("2026-12-02T10:00", 30), "fd")).hasMessageContaining("future");
        assertThatThrownBy(() -> service.book(at("2027-04-01T10:00", 30), "fd")).hasMessageContaining("90 days");
    }

    @Test
    void book_withSomeoneElsesEngagement_throws409() {
        Client other = new Client();
        other.setId(9L);
        Engagement theirs = new Engagement();
        theirs.setClient(other);
        when(clientRepository.findById(1L)).thenReturn(Optional.of(maria));
        when(engagementRepository.findById(7L)).thenReturn(Optional.of(theirs));

        assertThatThrownBy(() -> service.book(new BookAppointmentRequest(1L, 2L, 7L, ny("2026-12-04T10:00"), 30, "x"), "fd"))
            .hasMessageContaining("not this client's");
    }

    @Test
    void book_withNonPreparer_throws409() {
        sam.setRole(Role.REVIEWER);
        clientAndPreparerExist();

        assertThatThrownBy(() -> service.book(at("2026-12-04T10:00", 30), "fd")).hasMessageContaining("not an active preparer");
    }

    @Test
    void freeSlots_skipBookedPastAndClosedTimes() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(sam));
        when(appointmentRepository.overlapping(anyLong(), any(), any())).thenReturn(List.of(existing("2026-12-03T10:00", 60)));

        List<Instant> today = service.freeSlots(2L, LocalDate.of(2026, 12, 3), 30);

        // 9:00 is "now", 10:00 and 10:30 are booked; 9:30 to 16:30 otherwise free
        assertThat(today).first().isEqualTo(ny("2026-12-03T09:30"));
        assertThat(today).doesNotContain(ny("2026-12-03T09:00"), ny("2026-12-03T10:00"), ny("2026-12-03T10:30"));
        assertThat(today).last().isEqualTo(ny("2026-12-03T16:30"));
        assertThat(service.freeSlots(2L, LocalDate.of(2026, 12, 5), 30)).isEmpty();   // Saturday
    }

    @Test
    void bookForClient_onlyThirtyOrSixtyMinutesWithTheAssignedPreparer() {
        Engagement e = new Engagement();
        e.setClient(maria);
        assertThatThrownBy(() -> service.bookForClient(maria, e, ny("2026-12-04T10:00"), 45, "x", "client"))
            .hasMessageContaining("30 or 60");
        assertThatThrownBy(() -> service.bookForClient(maria, e, ny("2026-12-04T10:00"), 30, "x", "client"))
            .hasMessageContaining("No preparer");
    }

    @Test
    void cancel_onceAndOnlyBeforeItStarts() {
        Appointment a = existing("2026-12-04T10:00", 30);
        a.setId(5L);
        a.setStatus(AppointmentStatus.BOOKED);
        a.setClient(maria);
        a.setPreparer(sam);
        when(appointmentRepository.findById(5L)).thenReturn(Optional.of(a));

        assertThat(service.cancel(5L, "fd").status()).isEqualTo(AppointmentStatus.CANCELED);
        assertThat(a.getCanceledBy()).isEqualTo("fd");
        assertThatThrownBy(() -> service.cancel(5L, "fd")).hasMessageContaining("already canceled");

        Appointment started = existing("2026-12-03T08:30", 60);
        started.setStatus(AppointmentStatus.BOOKED);
        assertThatThrownBy(() -> service.cancelForClient(started, "client")).hasMessageContaining("already started");
    }

    @Test
    void search_rejectsAnEmptyWindow() {
        assertThatThrownBy(() -> service.search(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 5), null, null, false))
            .isInstanceOf(BusinessRuleException.class);
    }
}
