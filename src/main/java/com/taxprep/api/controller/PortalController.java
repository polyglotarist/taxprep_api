package com.taxprep.api.controller;

import com.taxprep.api.dto.request.RequestEstimateRequest;
import com.taxprep.api.dto.response.portal.PortalEstimateResponse;
import com.taxprep.api.dto.request.PayInvoiceRequest;
import com.taxprep.api.dto.request.MessageRequest;
import com.taxprep.api.dto.request.PortalBookingRequest;
import com.taxprep.api.dto.response.portal.PortalAppointmentResponse;
import com.taxprep.api.dto.request.SignLetterRequest;
import com.taxprep.api.dto.response.MessageResponse;
import com.taxprep.api.dto.response.portal.PortalDocumentResponse;
import com.taxprep.api.dto.response.portal.PortalEngagementResponse;
import com.taxprep.api.dto.response.portal.PortalInvoiceResponse;
import com.taxprep.api.dto.response.portal.PortalProfileResponse;
import com.taxprep.api.service.DocumentService;
import com.taxprep.api.service.PortalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

/** The client portal. Only CLIENT logins; everything is scoped to the signed-in client. */
@RestController
@RequestMapping("/api/v1/portal")
@RequiredArgsConstructor
@Tag(name = "Client portal", description = "A signed-in client's own returns, documents and invoices")
@PreAuthorize("hasRole('CLIENT')")
public class PortalController {

    private final PortalService portal;

    @GetMapping("/me")
    @Operation(summary = "My profile")
    public PortalProfileResponse me(@Parameter(hidden = true) Authentication auth) {
        return portal.me(auth.getName());
    }

    @GetMapping("/engagements")
    @Operation(summary = "My tax returns and other work, newest year first")
    public List<PortalEngagementResponse> engagements(@Parameter(hidden = true) Authentication auth) {
        return portal.engagements(auth.getName());
    }

    @PostMapping("/engagements/{id}/sign")
    @Operation(summary = "Sign the engagement letter by typing my full name")
    public PortalEngagementResponse sign(@PathVariable Long id, @Valid @RequestBody SignLetterRequest request,
                                         @Parameter(hidden = true) Authentication auth) {
        return portal.signLetter(auth.getName(), id, request.fullName());
    }

    @PostMapping("/engagements/{id}/sign-return")
    @Operation(summary = "Approve the finished return by typing my full name, so it can be filed")
    public PortalEngagementResponse signReturn(@PathVariable Long id, @Valid @RequestBody SignLetterRequest request,
                                               @Parameter(hidden = true) Authentication auth) {
        return portal.signReturn(auth.getName(), id, request.fullName());
    }

    @GetMapping("/estimates")
    @Operation(summary = "The prices I asked for, newest first")
    public List<PortalEstimateResponse> estimates(@Parameter(hidden = true) Authentication auth) {
        return portal.estimates(auth.getName());
    }

    @PostMapping("/estimates")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ask what a service would cost me")
    public PortalEstimateResponse requestEstimate(@Valid @RequestBody RequestEstimateRequest request,
                                                  @Parameter(hidden = true) Authentication auth) {
        return portal.requestEstimate(auth.getName(), request);
    }

    @PostMapping("/estimates/{id}/accept")
    @Operation(summary = "Accept the price: opens the engagement and sends me the letter to sign")
    public PortalEstimateResponse acceptEstimate(@PathVariable Long id, @Parameter(hidden = true) Authentication auth) {
        return portal.acceptEstimate(auth.getName(), id);
    }

    @PostMapping("/estimates/{id}/decline")
    @Operation(summary = "Turn the price down, or withdraw my request")
    public PortalEstimateResponse declineEstimate(@PathVariable Long id, @Parameter(hidden = true) Authentication auth) {
        return portal.declineEstimate(auth.getName(), id);
    }

    @PostMapping("/invoices/{id}/pay")
    @Operation(summary = "Pay the whole balance with a test card (no money moves)")
    public PortalInvoiceResponse pay(@PathVariable Long id, @Valid @RequestBody PayInvoiceRequest request,
                                     @Parameter(hidden = true) Authentication auth) {
        return portal.pay(auth.getName(), id, request.card());
    }

    @GetMapping("/engagements/{id}/documents")
    @Operation(summary = "The documents my preparer needs for this return")
    public List<PortalDocumentResponse> documents(@PathVariable Long id, @Parameter(hidden = true) Authentication auth) {
        return portal.documents(auth.getName(), id);
    }

    @PostMapping(path = "/documents/{id}/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload a document (PDF, JPEG or PNG, max 10 MB)")
    public PortalDocumentResponse upload(@PathVariable Long id, @RequestPart("file") MultipartFile file,
                                         @Parameter(hidden = true) Authentication auth) {
        return portal.upload(auth.getName(), id, file);
    }

    @GetMapping("/documents/{id}/file")
    @Operation(summary = "Download a document I uploaded")
    public ResponseEntity<Resource> download(@PathVariable Long id, @Parameter(hidden = true) Authentication auth) {
        DocumentService.StoredFile file = portal.download(auth.getName(), id);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(file.contentType()))
            .contentLength(file.sizeBytes())
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
            .header("X-Content-Type-Options", "nosniff")
            .body(file.resource());
    }

    @GetMapping("/invoices")
    @Operation(summary = "My issued and paid invoices")
    public List<PortalInvoiceResponse> invoices(@Parameter(hidden = true) Authentication auth) {
        return portal.invoices(auth.getName());
    }

    @GetMapping("/engagements/{id}/messages")
    @Operation(summary = "My conversation with the firm about this return; marks their messages read")
    public List<MessageResponse> messages(@PathVariable Long id, @Parameter(hidden = true) Authentication auth) {
        return portal.messages(auth.getName(), id);
    }

    @PostMapping("/engagements/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Write to the firm about this return")
    public MessageResponse sendMessage(@PathVariable Long id, @Valid @RequestBody MessageRequest request,
                                       @Parameter(hidden = true) Authentication auth) {
        return portal.sendMessage(auth.getName(), id, request.body());
    }

    @GetMapping("/appointments")
    @Operation(summary = "My upcoming appointments")
    public List<PortalAppointmentResponse> appointments(@Parameter(hidden = true) Authentication auth) {
        return portal.appointments(auth.getName());
    }

    @GetMapping("/engagements/{id}/slots")
    @Operation(summary = "Free times with the preparer of this return on a day")
    public List<Instant> slots(@PathVariable Long id,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                               @RequestParam(defaultValue = "30") int minutes,
                               @Parameter(hidden = true) Authentication auth) {
        return portal.slots(auth.getName(), id, date, minutes);
    }

    @PostMapping("/engagements/{id}/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Book 30 or 60 minutes with the preparer of this return")
    public PortalAppointmentResponse book(@PathVariable Long id, @Valid @RequestBody PortalBookingRequest request,
                                          @Parameter(hidden = true) Authentication auth) {
        return portal.book(auth.getName(), id, request.startsAt(), request.minutes(), request.topic());
    }

    @PostMapping("/appointments/{id}/cancel")
    @Operation(summary = "Cancel one of my appointments")
    public PortalAppointmentResponse cancelAppointment(@PathVariable Long id, @Parameter(hidden = true) Authentication auth) {
        return portal.cancelAppointment(auth.getName(), id);
    }
}
