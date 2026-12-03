package com.taxprep.api.dto.response.portal;

import com.taxprep.api.enums.DocumentStatus;
import com.taxprep.api.enums.DocumentType;

import java.time.Instant;

public record PortalDocumentResponse(
    Long id, DocumentType documentType, String description, boolean required, DocumentStatus status,
    String rejectionReason, String fileName, Long sizeBytes, Instant uploadedAt) {
}
