package com.taxprep.api.repository;

import com.taxprep.api.entity.Engagement;
import com.taxprep.api.enums.EngagementStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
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

    /** Per preparer: open engagements and how many of them are past due. Rows: [preparerId, open, overdue]. */
    @Query("""
        select e.preparer.id, count(e), sum(case when e.dueDate < :today then 1 else 0 end)
        from Engagement e
        where e.preparer is not null and e.status not in :closed
        group by e.preparer.id
        """)
    List<Object[]> workload(@Param("closed") Collection<EngagementStatus> closed, @Param("today") LocalDate today);

    long countByPreparerIdAndStatusNotIn(Long preparerId, Collection<EngagementStatus> closed);

    List<Engagement> findByPreparerIdAndStatusNotIn(Long preparerId, Collection<EngagementStatus> closed);

    /** The live extension engagement of a return, if any. */
    @EntityGraph(attributePaths = "service")
    Optional<Engagement> findFirstByExtendsEngagementIdAndStatusNot(Long returnId, EngagementStatus status);
}
