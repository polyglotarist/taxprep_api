package com.taxprep.api.integration;

import com.taxprep.api.TestcontainersConfiguration;
import com.taxprep.api.config.JpaAuditingConfig;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.Appointment;
import com.taxprep.api.entity.Client;
import com.taxprep.api.enums.AppointmentStatus;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.enums.Role;
import com.taxprep.api.repository.AppUserRepository;
import com.taxprep.api.repository.AppointmentRepository;
import com.taxprep.api.repository.ClientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The no_double_booking exclusion constraint, checked against real PostgreSQL with btree_gist. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfiguration.class, JpaAuditingConfig.class})
class AppointmentRepositoryIT {

    @Autowired AppointmentRepository appointmentRepository;
    @Autowired ClientRepository clientRepository;
    @Autowired AppUserRepository userRepository;

    Client client;
    AppUser sam;
    AppUser jordan;
    static final Instant TEN = Instant.parse("2027-02-03T15:00:00Z");

    @BeforeEach
    void seed() {
        client = new Client();
        client.setClientType(ClientType.INDIVIDUAL);
        client.setFirstName("Maria");
        client.setLastName("Lopez");
        client.setEmail("maria.appt@example.com");
        client = clientRepository.save(client);
        sam = user("sam.appt@taxprep.test");
        jordan = user("jordan.appt@taxprep.test");
    }

    private AppUser user(String email) {
        AppUser u = new AppUser();
        u.setEmail(email);
        u.setPasswordHash("x");
        u.setRole(Role.PREPARER);
        return userRepository.save(u);
    }

    private Appointment appt(AppUser preparer, Instant start, int minutes, AppointmentStatus status) {
        Appointment a = new Appointment();
        a.setClient(client);
        a.setPreparer(preparer);
        a.setStartsAt(start);
        a.setEndsAt(start.plusSeconds(minutes * 60L));
        a.setTopic("Test");
        a.setStatus(status);
        a.setBookedBy("test");
        a.setCreatedAt(Instant.now());
        return a;
    }

    @Test
    void overlappingBookingForTheSamePreparer_isRejectedByTheDatabase() {
        appointmentRepository.saveAndFlush(appt(sam, TEN, 60, AppointmentStatus.BOOKED));

        assertThatThrownBy(() -> appointmentRepository.saveAndFlush(appt(sam, TEN.plusSeconds(1800), 30, AppointmentStatus.BOOKED)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void backToBack_otherPreparers_andCanceledOnes_areAllowed() {
        appointmentRepository.saveAndFlush(appt(sam, TEN, 60, AppointmentStatus.BOOKED));
        appointmentRepository.saveAndFlush(appt(sam, TEN.plusSeconds(3600), 30, AppointmentStatus.BOOKED));   // starts as the first ends
        appointmentRepository.saveAndFlush(appt(jordan, TEN, 60, AppointmentStatus.BOOKED));                  // someone else
        appointmentRepository.saveAndFlush(appt(sam, TEN, 60, AppointmentStatus.CANCELED));                   // canceled doesn't count

        assertThat(appointmentRepository.overlapping(sam.getId(), TEN, TEN.plusSeconds(5400))).hasSize(2);
        assertThat(appointmentRepository.search(TEN.minusSeconds(60), TEN.plusSeconds(7200), sam.getId(), null, true)).hasSize(3);
        assertThat(appointmentRepository.search(TEN.minusSeconds(60), TEN.plusSeconds(7200), null, client.getId(), false)).hasSize(3);
    }
}
