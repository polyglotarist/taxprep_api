package com.taxprep.api.repository;

import com.taxprep.api.entity.ReviewRound;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ReviewRoundRepository extends JpaRepository<ReviewRound, Long> {

    List<ReviewRound> findByEngagementIdOrderByRoundAsc(Long engagementId);

    Optional<ReviewRound> findByEngagementIdAndDecisionIsNull(Long engagementId);

    int countByEngagementId(Long engagementId);

    /** Open rounds on returns that are in review, most urgent first. */
    @Query("""
        select r from ReviewRound r
        join fetch r.engagement e join fetch e.client join fetch e.service left join fetch e.preparer
        where r.decision is null and e.status = com.taxprep.api.enums.EngagementStatus.IN_REVIEW
        order by e.dueDate asc nulls last, r.submittedAt asc
        """)
    List<ReviewRound> queue();
}
