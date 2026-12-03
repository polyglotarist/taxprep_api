package com.taxprep.api.service.impl;

import com.taxprep.api.dto.request.BookAppointmentRequest;
import com.taxprep.api.dto.response.AppointmentResponse;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.Appointment;
import com.taxprep.api.entity.Client;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.enums.AppointmentStatus;
import com.taxprep.api.enums.Role;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.repository.AppUserRepository;
import com.taxprep.api.repository.AppointmentRepository;
import com.taxprep.api.repository.ClientRepository;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.service.AppointmentService;
import com.taxprep.api.service.FirmHours;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppointmentServiceImpl implements AppointmentService {

    static final int MAX_DAYS_AHEAD = 90;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE MMM d, h:mm a", Locale.US);

    private final AppointmentRepository appointmentRepository;
    private final ClientRepository clientRepository;
    private final AppUserRepository userRepository;
    private final EngagementRepository engagementRepository;
    private final FirmHours hours;
    private final Clock clock;

    @Override
    public List<AppointmentResponse> search(LocalDate from, LocalDate to, Long preparerId, Long clientId, boolean includeCanceled) {
        LocalDate start = from != null ? from : LocalDate.now(clock.withZone(hours.zone()));
        LocalDate end = to != null ? to : start.plusDays(14);
        if (!end.isAfter(start)) {
            throw new BusinessRuleException("'to' must be after 'from'");
        }
        return appointmentRepository.search(startOf(start), startOf(end), preparerId, clientId, includeCanceled).stream()
            .map(AppointmentServiceImpl::toResponse).toList();
    }

    @Override
    @Transactional
    public AppointmentResponse book(BookAppointmentRequest request, String actor) {
        Client client = clientRepository.findById(request.clientId())
            .orElseThrow(() -> new ResourceNotFoundException("Client", request.clientId()));
        Engagement engagement = null;
        if (request.engagementId() != null) {
            engagement = engagementRepository.findById(request.engagementId())
                .filter(e -> e.getClient().getId().equals(client.getId()))
                .orElseThrow(() -> new BusinessRuleException("Engagement " + request.engagementId() + " is not this client's"));
        }
        AppUser preparer = userRepository.findById(request.preparerId())
            .orElseThrow(() -> new ResourceNotFoundException("User", request.preparerId()));
        return toResponse(create(client, preparer, engagement, request.startsAt(), request.minutes(), request.topic(), actor));
    }

    @Override
    @Transactional
    public AppointmentResponse cancel(Long id, String actor) {
        Appointment a = appointmentRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Appointment", id));
        doCancel(a, actor);
        return toResponse(a);
    }

    @Override
    public List<Instant> freeSlots(Long preparerId, LocalDate day, int minutes) {
        AppUser preparer = userRepository.findById(preparerId).orElseThrow(() -> new ResourceNotFoundException("User", preparerId));
        requireActivePreparer(preparer);
        checkLength(minutes);
        if (!hours.isOpenOn(day.getDayOfWeek())) {
            return List.of();
        }
        Instant open = day.atTime(FirmHours.OPENS).atZone(hours.zone()).toInstant();
        Instant close = day.atTime(FirmHours.CLOSES).atZone(hours.zone()).toInstant();
        Instant now = clock.instant();
        Instant latest = now.plus(Duration.ofDays(MAX_DAYS_AHEAD));
        List<Appointment> booked = appointmentRepository.overlapping(preparerId, open, close);
        List<Instant> free = new ArrayList<>();
        for (Instant start = open; !start.plus(Duration.ofMinutes(minutes)).isAfter(close); start = start.plus(Duration.ofMinutes(30))) {
            Instant s = start;
            Instant e = start.plus(Duration.ofMinutes(minutes));
            boolean clash = booked.stream().anyMatch(a -> a.getStartsAt().isBefore(e) && a.getEndsAt().isAfter(s));
            if (s.isAfter(now) && !s.isAfter(latest) && !clash) {
                free.add(s);
            }
        }
        return free;
    }

    @Override
    @Transactional
    public Appointment bookForClient(Client client, Engagement engagement, Instant startsAt, int minutes, String topic, String actor) {
        if (minutes != 30 && minutes != 60) {
            throw new BusinessRuleException("Appointments booked online are 30 or 60 minutes");
        }
        if (engagement.getPreparer() == null) {
            throw new BusinessRuleException("No preparer is assigned to this return yet; please send us a message instead");
        }
        return create(client, engagement.getPreparer(), engagement, startsAt, minutes, topic, actor);
    }

    @Override
    public List<Appointment> upcomingForClient(Long clientId) {
        Instant now = clock.instant();
        return appointmentRepository.search(now, now.plus(Duration.ofDays(MAX_DAYS_AHEAD + 1)), null, clientId, false);
    }

    @Override
    @Transactional
    public void cancelForClient(Appointment appointment, String actor) {
        doCancel(appointment, actor);
    }

    private Appointment create(Client client, AppUser preparer, Engagement engagement, Instant startsAt, int minutes,
                               String topic, String actor) {
        if (client.isAnonymised()) {
            throw new BusinessRuleException("Client " + client.getId() + " is anonymised");
        }
        requireActivePreparer(preparer);
        checkLength(minutes);
        Instant endsAt = startsAt.plus(Duration.ofMinutes(minutes));
        checkTime(startsAt, endsAt);
        if (!appointmentRepository.overlapping(preparer.getId(), startsAt, endsAt).isEmpty()) {
            throw new BusinessRuleException(preparer.displayName() + " already has an appointment at "
                + WHEN.format(startsAt.atZone(hours.zone())));
        }
        Appointment a = new Appointment();
        a.setClient(client);
        a.setPreparer(preparer);
        a.setEngagement(engagement);
        a.setStartsAt(startsAt);
        a.setEndsAt(endsAt);
        a.setTopic(topic.trim());
        a.setStatus(AppointmentStatus.BOOKED);
        a.setBookedBy(actor);
        a.setCreatedAt(clock.instant());
        // saveAndFlush so a race past the check above hits the database's no_double_booking constraint here (409)
        Appointment saved = appointmentRepository.saveAndFlush(a);
        log.info("Appointment {} booked: client {}, preparer {}, {} min", saved.getId(), client.getId(), preparer.getId(), minutes);
        return saved;
    }

    private void doCancel(Appointment a, String actor) {
        if (a.getStatus() == AppointmentStatus.CANCELED) {
            throw new BusinessRuleException("Appointment " + a.getId() + " is already canceled");
        }
        if (!a.getStartsAt().isAfter(clock.instant())) {
            throw new BusinessRuleException("Appointment " + a.getId() + " has already started");
        }
        a.setStatus(AppointmentStatus.CANCELED);
        a.setCanceledBy(actor);
        log.info("Appointment {} canceled", a.getId());
    }

    private static void requireActivePreparer(AppUser preparer) {
        if (preparer.getRole() != Role.PREPARER || !preparer.isEnabled()) {
            throw new BusinessRuleException(preparer.displayName() + " is not an active preparer");
        }
    }

    private static void checkLength(int minutes) {
        if (minutes < 15 || minutes > 120 || minutes % 15 != 0) {
            throw new BusinessRuleException("Appointments are 15 to 120 minutes, in steps of 15");
        }
    }

    private void checkTime(Instant start, Instant end) {
        Instant now = clock.instant();
        if (!start.isAfter(now)) {
            throw new BusinessRuleException("Pick a time in the future");
        }
        if (start.isAfter(now.plus(Duration.ofDays(MAX_DAYS_AHEAD)))) {
            throw new BusinessRuleException("Appointments can be booked up to " + MAX_DAYS_AHEAD + " days ahead");
        }
        ZonedDateTime local = start.atZone(hours.zone());
        if (local.getMinute() % 15 != 0 || local.getSecond() != 0 || local.getNano() != 0) {
            throw new BusinessRuleException("Appointments start on the hour or at :15, :30 or :45");
        }
        ZonedDateTime localEnd = end.atZone(hours.zone());
        if (!hours.isOpenOn(local.getDayOfWeek()) || local.toLocalTime().isBefore(FirmHours.OPENS)
                || localEnd.toLocalTime().isAfter(FirmHours.CLOSES) || !localEnd.toLocalDate().equals(local.toLocalDate())) {
            throw new BusinessRuleException("The office takes appointments Monday to Friday, "
                + "9:00 AM to 5:00 PM (" + hours.zone().getId() + ")");
        }
    }

    private Instant startOf(LocalDate day) {
        return day.atStartOfDay(hours.zone()).toInstant();
    }

    static AppointmentResponse toResponse(Appointment a) {
        Engagement e = a.getEngagement();
        return new AppointmentResponse(a.getId(), a.getClient().getId(), a.getClient().displayName(), a.getPreparer().getId(),
            a.getPreparer().displayName(), e == null ? null : e.getId(),
            e == null ? null : e.getService().getCode() + " · " + e.getTaxYear(),
            a.getStartsAt(), a.getEndsAt(), a.getTopic(), a.getStatus(), a.getBookedBy());
    }
}
