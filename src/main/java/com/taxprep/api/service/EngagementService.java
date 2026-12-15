package com.taxprep.api.service;

import java.math.BigDecimal;
import com.taxprep.api.dto.request.CreateEngagementRequest;
import com.taxprep.api.dto.response.EngagementResponse;
import com.taxprep.api.dto.response.StatusChangeResponse;
import com.taxprep.api.enums.EngagementStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface EngagementService {
    EngagementResponse create(CreateEngagementRequest request, String actor);
    /** Opens an engagement at the agreed price and sends its letter for signature. Only EstimateService calls this. */
    EngagementResponse openFromEstimate(CreateEngagementRequest request, BigDecimal fee, String actor);
    EngagementResponse getById(Long id);
    Page<EngagementResponse> search(EngagementStatus status, Long clientId, Long preparerId, Short taxYear,
                                    Pageable pageable);
    EngagementResponse changeStatus(Long id, EngagementStatus target, String note, String actor);
    /** Closes a review: IN_REVIEW -> READY_TO_FILE or IN_PREP. Only ReviewService calls this. */
    EngagementResponse completeReview(Long id, EngagementStatus target, String note, String actor);
    /** What the return says (refund or tax owed); the preparer sets it before sending the return to review. */
    EngagementResponse setResult(Long id, BigDecimal amount);
    /** The client approved the finished return, in the portal or on paper. Filing needs this. */
    EngagementResponse signReturn(Long id, String note, String actor);
    EngagementResponse assignPreparer(Long id, Long preparerId);
    EngagementResponse setExtension(Long id, boolean extensionFiled);
    List<StatusChangeResponse> history(Long id);
}
