package com.taxprep.api.dto.response;

import com.taxprep.api.enums.DocumentStatus;
import com.taxprep.api.enums.DocumentType;

import java.time.Instant;

public record DocumentResponse(
    Long id,
    Long engagementId,
    DocumentType documentType,
    String description,
    boolean required,
    DocumentStatus status,
    String rejectionReason,
    String fileName,
    String contentType,
    Long sizeBytes,
    String uploadedBy,
    Instant uploadedAt,
    String reviewedBy,
    Instant reviewedAt) {
}
