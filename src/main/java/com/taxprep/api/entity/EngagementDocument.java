package com.taxprep.api.entity;

import com.taxprep.api.enums.DocumentStatus;
import com.taxprep.api.enums.DocumentType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** One line of an engagement's document checklist, plus the uploaded file's metadata (the bytes live in FileStorage). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "engagement_document")
public class EngagementDocument extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "engagement_id")
    private Engagement engagement;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DocumentType documentType;

    @Column(nullable = false, length = 200)
    private String description;

    @Column(nullable = false)
    private boolean required;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DocumentStatus status;

    @Column(length = 500)
    private String rejectionReason;

    private String fileName;

    @Column(length = 100)
    private String contentType;

    private Long sizeBytes;

    @Column(length = 100, unique = true)
    private String storageKey;

    private String uploadedBy;

    private Instant uploadedAt;

    private String reviewedBy;

    private Instant reviewedAt;
}
