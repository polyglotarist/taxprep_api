package com.taxprep.api.service;

import com.taxprep.api.dto.request.CreateEngagementRequest;
import com.taxprep.api.dto.response.EngagementResponse;
import com.taxprep.api.dto.response.StatusChangeResponse;
import com.taxprep.api.enums.EngagementStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface EngagementService {
    EngagementResponse create(CreateEngagementRequest request, String actor);
    EngagementResponse getById(Long id);
    Page<EngagementResponse> search(EngagementStatus status, Long clientId, Long preparerId, Short taxYear,
                                    Pageable pageable);
    EngagementResponse changeStatus(Long id, EngagementStatus target, String note, String actor);
    /** Closes a review: IN_REVIEW -> READY_TO_FILE or IN_PREP. Only ReviewService calls this. */
    EngagementResponse completeReview(Long id, EngagementStatus target, String note, String actor);
    EngagementResponse assignPreparer(Long id, Long preparerId);
    EngagementResponse setExtension(Long id, boolean extensionFiled);
    List<StatusChangeResponse> history(Long id);
}
