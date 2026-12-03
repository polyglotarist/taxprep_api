package com.taxprep.api.repository;

import com.taxprep.api.entity.RequiredDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RequiredDocumentRepository extends JpaRepository<RequiredDocument, Long> {
    List<RequiredDocument> findByServiceIdOrderByIdAsc(Long serviceId);
}
