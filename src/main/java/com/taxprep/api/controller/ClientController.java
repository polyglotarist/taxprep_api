package com.taxprep.api.controller;

import com.taxprep.api.dto.request.ClientRequest;
import com.taxprep.api.dto.request.PortalAccessRequest;
import com.taxprep.api.dto.response.ClientResponse;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.service.ClientService;
import com.taxprep.api.service.PortalAccessService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/clients")
@RequiredArgsConstructor
@Tag(name = "Clients", description = "Individual and business clients")
@PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER','REVIEWER')")
public class ClientController {

    private final ClientService clientService;
    private final PortalAccessService portalAccess;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER')")
    @Operation(summary = "Onboard a client")
    public ResponseEntity<ClientResponse> create(@Valid @RequestBody ClientRequest request) {
        ClientResponse created = clientService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/clients/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a client (also serves as the personal-data export)")
    public ClientResponse getById(@PathVariable Long id) {
        return clientService.getById(id);
    }

    @GetMapping
    @Operation(summary = "Search clients by name, business name or email, optionally by type")
    public Page<ClientResponse> search(@RequestParam(required = false) String query,
                                       @RequestParam(required = false) ClientType type,
                                       @ParameterObject Pageable pageable) {
        return clientService.search(query, type, pageable);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER')")
    @Operation(summary = "Update a client")
    public ClientResponse update(@PathVariable Long id, @Valid @RequestBody ClientRequest request) {
        return clientService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Anonymise a client (keeps engagement history, wipes personal data)")
    public ResponseEntity<Void> anonymise(@PathVariable Long id) {
        clientService.anonymise(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/portal-access")
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK')")
    @Operation(summary = "Give the client a portal login (or reset it): login email and first password")
    public ClientResponse grantPortalAccess(@PathVariable Long id, @Valid @RequestBody PortalAccessRequest request) {
        return portalAccess.grant(id, request);
    }

    @DeleteMapping("/{id}/portal-access")
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK')")
    @Operation(summary = "Turn off the client's portal login")
    public ClientResponse revokePortalAccess(@PathVariable Long id) {
        return portalAccess.revoke(id);
    }
}
