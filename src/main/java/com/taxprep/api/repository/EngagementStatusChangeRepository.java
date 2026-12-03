package com.taxprep.api.repository;

import com.taxprep.api.entity.EngagementStatusChange;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EngagementStatusChangeRepository extends JpaRepository<EngagementStatusChange, Long> {
    List<EngagementStatusChange> findByEngagementIdOrderByChangedAtAscIdAsc(Long engagementId);
}
