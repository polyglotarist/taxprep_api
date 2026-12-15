package com.taxprep.api.repository;

import com.taxprep.api.entity.EstimateRequest;
import com.taxprep.api.enums.EstimateStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EstimateRequestRepository extends JpaRepository<EstimateRequest, Long> {

    @Override
    @EntityGraph(attributePaths = {"client", "service", "preparer"})
    Optional<EstimateRequest> findById(Long id);

    /** Oldest first: whoever has waited longest is answered first. */
    @EntityGraph(attributePaths = {"client", "service", "preparer"})
    List<EstimateRequest> findByStatusInOrderByCreatedAtAscIdAsc(Collection<EstimateStatus> statuses);

    @EntityGraph(attributePaths = {"client", "service", "preparer"})
    List<EstimateRequest> findByClientIdOrderByIdDesc(Long clientId);

    boolean existsByClientIdAndServiceIdAndTaxYearAndStatusIn(Long clientId, Long serviceId, Short taxYear,
                                                              Collection<EstimateStatus> statuses);
}
