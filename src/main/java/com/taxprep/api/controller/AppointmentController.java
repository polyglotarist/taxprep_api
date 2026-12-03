package com.taxprep.api.controller;

import com.taxprep.api.dto.request.BookAppointmentRequest;
import com.taxprep.api.dto.response.AppointmentResponse;
import com.taxprep.api.service.AppointmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/appointments")
@RequiredArgsConstructor
@Tag(name = "Appointments", description = "Meetings with clients; a preparer is never double-booked")
@PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER','REVIEWER')")
public class AppointmentController {

    private final AppointmentService appointmentService;

    @GetMapping
    @Operation(summary = "Appointments between two days (default: today and the next 14 days), firm time zone")
    public List<AppointmentResponse> search(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long preparerId,
            @RequestParam(required = false) Long clientId,
            @RequestParam(defaultValue = "false") boolean includeCanceled) {
        return appointmentService.search(from, to, preparerId, clientId, includeCanceled);
    }

    @GetMapping("/slots")
    @Operation(summary = "A preparer's free start times on a day, every 30 minutes")
    public List<Instant> slots(@RequestParam Long preparerId,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                               @RequestParam(defaultValue = "30") int minutes) {
        return appointmentService.freeSlots(preparerId, date, minutes);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER')")
    @Operation(summary = "Book an appointment (weekdays 9-5, 15-120 minutes, no overlap for the preparer)")
    public ResponseEntity<AppointmentResponse> book(@Valid @RequestBody BookAppointmentRequest request,
                                                    @Parameter(hidden = true) Authentication auth) {
        AppointmentResponse booked = appointmentService.book(request, auth.getName());
        return ResponseEntity.created(URI.create("/api/v1/appointments/" + booked.id())).body(booked);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER')")
    @Operation(summary = "Cancel an appointment that hasn't started")
    public AppointmentResponse cancel(@PathVariable Long id, @Parameter(hidden = true) Authentication auth) {
        return appointmentService.cancel(id, auth.getName());
    }
}
