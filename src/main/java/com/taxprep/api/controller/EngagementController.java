package com.taxprep.api.controller;

import com.taxprep.api.dto.request.ReturnResultRequest;
import com.taxprep.api.dto.request.AssignPreparerRequest;
import com.taxprep.api.dto.request.ChangeEngagementStatusRequest;
import com.taxprep.api.dto.request.CreateEngagementRequest;
import com.taxprep.api.dto.request.ExtensionRequest;
import com.taxprep.api.dto.response.EngagementResponse;
import com.taxprep.api.dto.response.StatusChangeResponse;
import com.taxprep.api.enums.EngagementStatus;
import com.taxprep.api.service.EngagementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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
import java.util.List;

@RestController
@RequestMapping("/api/v1/engagements")
@RequiredArgsConstructor
@Tag(name = "Engagements", description = "A service for a client for one tax year, and its status")
@PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER','REVIEWER')")
public class EngagementController {

    private final EngagementService engagementService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER')")
    @Operation(summary = "Open an engagement (starts in DRAFT, fee quoted from the catalog)")
    @ApiResponse(responseCode = "201", description = "Engagement created")
    @ApiResponse(responseCode = "409", description = "Duplicate for this client, service and year; anonymised client; inactive service; future year")
    public ResponseEntity<EngagementResponse> create(@Valid @RequestBody CreateEngagementRequest request,
                                                     @Parameter(hidden = true) Authentication auth) {
        EngagementResponse created = engagementService.create(request, auth.getName());
        return ResponseEntity.created(URI.create("/api/v1/engagements/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an engagement")
    public EngagementResponse getById(@PathVariable Long id) {
        return engagementService.getById(id);
    }

    @GetMapping
    @Operation(summary = "List engagements; filter by status, client, preparer and tax year")
    public Page<EngagementResponse> search(@RequestParam(required = false) EngagementStatus status,
                                           @RequestParam(required = false) Long clientId,
                                           @RequestParam(required = false) Long preparerId,
                                           @RequestParam(required = false) Short taxYear,
                                           @ParameterObject Pageable pageable) {
        return engagementService.search(status, clientId, preparerId, taxYear, pageable);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Move an engagement to its next status (see allowedNextStatuses)")
    @ApiResponse(responseCode = "409", description = "Move not allowed from the current status")
    public EngagementResponse changeStatus(@PathVariable Long id,
                                           @Valid @RequestBody ChangeEngagementStatusRequest request,
                                           @Parameter(hidden = true) Authentication auth) {
        return engagementService.changeStatus(id, request.status(), request.note(), auth.getName());
    }

    @PatchMapping("/{id}/result")
    @PreAuthorize("hasAnyRole('ADMIN','PREPARER')")
    @Operation(summary = "Enter what the return says: refund (positive) or tax owed (negative)")
    public EngagementResponse setResult(@PathVariable Long id, @Valid @RequestBody ReturnResultRequest request) {
        return engagementService.setResult(id, request.amount());
    }

    @PostMapping("/{id}/paper-signature")
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER')")
    @Operation(summary = "Record that the client signed the finished return on paper")
    public EngagementResponse paperSignature(@PathVariable Long id, @Parameter(hidden = true) Authentication auth) {
        return engagementService.signReturn(id, "Return signed by the client on paper", auth.getName());
    }

    @PatchMapping("/{id}/preparer")
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK')")
    @Operation(summary = "Assign or reassign the preparer")
    public EngagementResponse assignPreparer(@PathVariable Long id, @Valid @RequestBody AssignPreparerRequest request) {
        return engagementService.assignPreparer(id, request.preparerId());
    }

    @PatchMapping("/{id}/extension")
    @PreAuthorize("hasAnyRole('ADMIN','PREPARER')")
    @Operation(summary = "Record that an extension was filed (moves the due date six months)")
    public EngagementResponse setExtension(@PathVariable Long id, @Valid @RequestBody ExtensionRequest request) {
        return engagementService.setExtension(id, request.extensionFiled());
    }

    @GetMapping("/{id}/history")
    @Operation(summary = "Status history, oldest first")
    public List<StatusChangeResponse> history(@PathVariable Long id) {
        return engagementService.history(id);
    }
}
