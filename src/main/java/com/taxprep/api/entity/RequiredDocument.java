package com.taxprep.api.entity;

import com.taxprep.api.enums.DocumentType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Template row: a document a service needs. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "required_document")
public class RequiredDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tax_service_id", nullable = false)
    private Long serviceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DocumentType documentType;

    @Column(nullable = false, length = 200)
    private String description;

    @Column(nullable = false)
    private boolean required;
}
