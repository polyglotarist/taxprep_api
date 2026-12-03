package com.taxprep.api.repository;

import com.taxprep.api.entity.EngagementDocument;
import com.taxprep.api.enums.DocumentStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EngagementDocumentRepository extends JpaRepository<EngagementDocument, Long> {

    List<EngagementDocument> findByEngagementIdOrderByIdAsc(Long engagementId);

    @Override
    @EntityGraph(attributePaths = "engagement")
    Optional<EngagementDocument> findById(Long id);

    /** Required checklist items that are not yet accepted or waived. */
    @Query("""
        select count(d) from EngagementDocument d
        where d.engagement.id = :engagementId and d.required = true and d.status not in :done
        """)
    long countOpenRequired(@Param("engagementId") Long engagementId,
                           @Param("done") Collection<DocumentStatus> done);
}
