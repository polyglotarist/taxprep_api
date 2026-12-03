package com.taxprep.api.controller;

import com.taxprep.api.dto.request.AddInvoiceLineRequest;
import com.taxprep.api.dto.request.CreateInvoiceRequest;
import com.taxprep.api.dto.request.RecordPaymentRequest;
import com.taxprep.api.dto.response.InvoiceResponse;
import com.taxprep.api.enums.InvoiceStatus;
import com.taxprep.api.service.InvoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/invoices")
@RequiredArgsConstructor
@Tag(name = "Billing", description = "Invoices and recorded payments (nothing is charged)")
@PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER','REVIEWER')")
public class InvoiceController {

    private final InvoiceService invoiceService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK')")
    @Operation(summary = "Create a DRAFT invoice for an engagement, starting with its quoted fee")
    public ResponseEntity<InvoiceResponse> create(@Valid @RequestBody CreateInvoiceRequest request) {
        InvoiceResponse created = invoiceService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/invoices/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an invoice with lines, payments and totals")
    public InvoiceResponse getById(@PathVariable Long id) {
        return invoiceService.getById(id);
    }

    @GetMapping
    @Operation(summary = "List invoices; filter by status, client and engagement")
    public Page<InvoiceResponse> search(@RequestParam(required = false) InvoiceStatus status,
                                        @RequestParam(required = false) Long clientId,
                                        @RequestParam(required = false) Long engagementId,
                                        @ParameterObject Pageable pageable) {
        return invoiceService.search(status, clientId, engagementId, pageable);
    }

    @PostMapping("/{id}/lines")
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER')")
    @Operation(summary = "Add an EXTRA or DISCOUNT line to a DRAFT invoice")
    public InvoiceResponse addLine(@PathVariable Long id, @Valid @RequestBody AddInvoiceLineRequest request) {
        return invoiceService.addLine(id, request);
    }

    @DeleteMapping("/{id}/lines/{lineId}")
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER')")
    @Operation(summary = "Remove an EXTRA or DISCOUNT line from a DRAFT invoice")
    public InvoiceResponse removeLine(@PathVariable Long id, @PathVariable Long lineId) {
        return invoiceService.removeLine(id, lineId);
    }

    @PostMapping("/{id}/issue")
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK')")
    @Operation(summary = "Issue a DRAFT invoice: due in 30 days, lines can no longer change")
    public InvoiceResponse issue(@PathVariable Long id) {
        return invoiceService.issue(id);
    }

    @PostMapping("/{id}/payments")
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK')")
    @Operation(summary = "Record a payment received; the invoice becomes PAID when the balance is zero")
    public InvoiceResponse recordPayment(@PathVariable Long id, @Valid @RequestBody RecordPaymentRequest request,
                                         @Parameter(hidden = true) Authentication auth) {
        return invoiceService.recordPayment(id, request, auth.getName());
    }

    @PostMapping("/{id}/void")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Void an unpaid invoice (a new one can then be created for the engagement)")
    public InvoiceResponse voidInvoice(@PathVariable Long id) {
        return invoiceService.voidInvoice(id);
    }
}
