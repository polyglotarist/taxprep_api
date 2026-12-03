package com.taxprep.api.repository;

import com.taxprep.api.entity.Invoice;
import com.taxprep.api.enums.InvoiceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    @Query(value = "select nextval('invoice_number_seq')", nativeQuery = true)
    long nextInvoiceSequence();

    @Query("""
        select count(i) > 0 from Invoice i
        where i.engagement.id = :engagementId and i.status <> com.taxprep.api.enums.InvoiceStatus.VOID
        """)
    boolean existsLiveForEngagement(@Param("engagementId") Long engagementId);

    @Override
    @EntityGraph(attributePaths = {"engagement", "engagement.client", "engagement.service"})
    Optional<Invoice> findById(Long id);

    @EntityGraph(attributePaths = {"engagement", "engagement.client", "engagement.service"})
    @Query("""
        select i from Invoice i
        where (:status is null or i.status = :status)
          and (:clientId is null or i.engagement.client.id = :clientId)
          and (:engagementId is null or i.engagement.id = :engagementId)
        """)
    Page<Invoice> search(@Param("status") InvoiceStatus status, @Param("clientId") Long clientId,
                         @Param("engagementId") Long engagementId, Pageable pageable);
}
