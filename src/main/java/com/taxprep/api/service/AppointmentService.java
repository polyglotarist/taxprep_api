package com.taxprep.api.service;

import com.taxprep.api.dto.request.BookAppointmentRequest;
import com.taxprep.api.dto.response.AppointmentResponse;
import com.taxprep.api.entity.Appointment;
import com.taxprep.api.entity.Client;
import com.taxprep.api.entity.Engagement;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public interface AppointmentService {
    List<AppointmentResponse> search(LocalDate from, LocalDate to, Long preparerId, Long clientId, boolean includeCanceled);
    AppointmentResponse book(BookAppointmentRequest request, String actor);
    AppointmentResponse cancel(Long id, String actor);

    /** Free start times for a preparer on a day (firm time zone), every 30 minutes, for the given length. */
    List<Instant> freeSlots(Long preparerId, LocalDate day, int minutes);

    /** Portal: book with the engagement's preparer. The caller has checked the engagement is the client's. */
    Appointment bookForClient(Client client, Engagement engagement, Instant startsAt, int minutes, String topic, String actor);
    List<Appointment> upcomingForClient(Long clientId);
    void cancelForClient(Appointment appointment, String actor);
}
