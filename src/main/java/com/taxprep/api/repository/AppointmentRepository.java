package com.taxprep.api.repository;

import com.taxprep.api.entity.Appointment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    /** Booked appointments of a preparer that overlap [from, to). */
    @Query("""
        select a from Appointment a
        where a.preparer.id = :preparerId and a.status = com.taxprep.api.enums.AppointmentStatus.BOOKED
          and a.startsAt < :to and a.endsAt > :from
        """)
    List<Appointment> overlapping(@Param("preparerId") Long preparerId, @Param("from") Instant from, @Param("to") Instant to);

    /** Every filter is optional except the window. */
    @EntityGraph(attributePaths = {"client", "preparer", "engagement", "engagement.service"})
    @Query("""
        select a from Appointment a
        where a.startsAt >= :from and a.startsAt < :to
          and (:preparerId is null or a.preparer.id = :preparerId)
          and (:clientId is null or a.client.id = :clientId)
          and (:includeCanceled = true or a.status = com.taxprep.api.enums.AppointmentStatus.BOOKED)
        order by a.startsAt
        """)
    List<Appointment> search(@Param("from") Instant from, @Param("to") Instant to, @Param("preparerId") Long preparerId,
                             @Param("clientId") Long clientId, @Param("includeCanceled") boolean includeCanceled);

    @Override
    @EntityGraph(attributePaths = {"client", "preparer", "engagement", "engagement.service"})
    Optional<Appointment> findById(Long id);
}
