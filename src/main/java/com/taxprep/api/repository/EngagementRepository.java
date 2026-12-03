package com.taxprep.api.repository;

import com.taxprep.api.entity.Engagement;
import com.taxprep.api.enums.EngagementStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EngagementRepository extends JpaRepository<Engagement, Long> {

    @Query("""
        select count(e) > 0 from Engagement e
        where e.client.id = :clientId and e.service.id = :serviceId and e.taxYear = :taxYear
          and e.status <> com.taxprep.api.enums.EngagementStatus.CANCELED
        """)
    boolean existsLive(@Param("clientId") Long clientId, @Param("serviceId") Long serviceId,
                       @Param("taxYear") Short taxYear);

    @Override
    @EntityGraph(attributePaths = {"client", "service", "preparer"})
    Optional<Engagement> findById(Long id);

    /** Every filter is optional. */
    @EntityGraph(attributePaths = {"client", "service", "preparer"})
    @Query("""
        select e from Engagement e
        where (:status is null or e.status = :status)
          and (:clientId is null or e.client.id = :clientId)
          and (:preparerId is null or e.preparer.id = :preparerId)
          and (:taxYear is null or e.taxYear = :taxYear)
        """)
    Page<Engagement> search(@Param("status") EngagementStatus status, @Param("clientId") Long clientId,
                            @Param("preparerId") Long preparerId, @Param("taxYear") Short taxYear,
                            Pageable pageable);
}
