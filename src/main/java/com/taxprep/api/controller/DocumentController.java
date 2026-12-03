package com.taxprep.api.controller;

import com.taxprep.api.dto.request.AddDocumentRequest;
import com.taxprep.api.dto.request.ReviewDocumentRequest;
import com.taxprep.api.dto.response.ChecklistResponse;
import com.taxprep.api.dto.response.DocumentResponse;
import com.taxprep.api.service.DocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Documents", description = "Per-engagement document checklist, uploads and review")
@PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER','REVIEWER')")
public class DocumentController {

    private final DocumentService documentService;

    @GetMapping("/engagements/{engagementId}/documents")
    @Operation(summary = "The engagement's document checklist with percent complete")
    public ChecklistResponse checklist(@PathVariable Long engagementId) {
        return documentService.checklist(engagementId);
    }

    @PostMapping("/engagements/{engagementId}/documents")
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER')")
    @Operation(summary = "Ask the client for one more document")
    public ResponseEntity<DocumentResponse> addItem(@PathVariable Long engagementId,
                                                    @Valid @RequestBody AddDocumentRequest request) {
        DocumentResponse created = documentService.addItem(engagementId, request);
        return ResponseEntity.created(URI.create("/api/v1/documents/" + created.id())).body(created);
    }

    @PostMapping(path = "/documents/{id}/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER')")
    @Operation(summary = "Upload the file for a checklist item (PDF, JPEG or PNG, max 10 MB)")
    public DocumentResponse upload(@PathVariable Long id, @RequestPart("file") MultipartFile file,
                                   @Parameter(hidden = true) Authentication auth) {
        return documentService.upload(id, file, auth.getName());
    }

    @GetMapping("/documents/{id}/file")
    @Operation(summary = "Download the uploaded file")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        DocumentService.StoredFile file = documentService.download(id);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(file.contentType()))
            .contentLength(file.sizeBytes())
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
            .header("X-Content-Type-Options", "nosniff")
            .body(file.resource());
    }

    @PatchMapping("/documents/{id}/review")
    @PreAuthorize("hasAnyRole('ADMIN','PREPARER','REVIEWER')")
    @Operation(summary = "Accept or reject a received file, or waive an item that isn't needed")
    public DocumentResponse review(@PathVariable Long id, @Valid @RequestBody ReviewDocumentRequest request,
                                   @Parameter(hidden = true) Authentication auth) {
        return documentService.review(id, request, auth.getName());
    }
}
