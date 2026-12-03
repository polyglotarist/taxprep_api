package com.taxprep.api.service;

import com.taxprep.api.dto.response.EngagementResponse;
import com.taxprep.api.dto.response.ReviewQueueItem;
import com.taxprep.api.dto.response.ReviewRoundResponse;

import java.util.List;

public interface ReviewService {
    List<ReviewQueueItem> queue();
    List<ReviewRoundResponse> rounds(Long engagementId);
    EngagementResponse approve(Long engagementId, String comments, String reviewer);
    EngagementResponse sendBack(Long engagementId, String comments, String reviewer);
}
