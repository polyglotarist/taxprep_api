package com.taxprep.api.service.impl;

import com.taxprep.api.dto.response.EngagementResponse;
import com.taxprep.api.dto.response.ReviewQueueItem;
import com.taxprep.api.dto.response.ReviewRoundResponse;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.ReviewRound;
import com.taxprep.api.enums.EngagementStatus;
import com.taxprep.api.enums.ReviewOutcome;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.repository.ReviewRoundRepository;
import com.taxprep.api.service.EngagementService;
import com.taxprep.api.service.ReviewService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRoundRepository roundRepository;
    private final EngagementRepository engagementRepository;
    private final EngagementService engagementService;
    private final Clock clock;

    @Override
    public List<ReviewQueueItem> queue() {
        return roundRepository.queue().stream().map(r -> {
            Engagement e = r.getEngagement();
            return new ReviewQueueItem(e.getId(), e.getClient().displayName(), e.getService().getCode(), e.getTaxYear(),
                e.getDueDate(), e.getPreparer() == null ? null : e.getPreparer().displayName(), r.getRound(),
                r.getSubmittedBy(), r.getSubmittedAt());
        }).toList();
    }

    @Override
    public List<ReviewRoundResponse> rounds(Long engagementId) {
        if (!engagementRepository.existsById(engagementId)) {
            throw new ResourceNotFoundException("Engagement", engagementId);
        }
        return roundRepository.findByEngagementIdOrderByRoundAsc(engagementId).stream()
            .map(ReviewServiceImpl::toResponse).toList();
    }

    @Override
    @Transactional
    public EngagementResponse approve(Long engagementId, String comments, String reviewer) {
        return decide(engagementId, ReviewOutcome.APPROVED, comments, reviewer);
    }

    @Override
    @Transactional
    public EngagementResponse sendBack(Long engagementId, String comments, String reviewer) {
        if (comments == null || comments.isBlank()) {
            throw new BusinessRuleException("Tell the preparer what to fix when sending a return back");
        }
        return decide(engagementId, ReviewOutcome.RETURNED, comments, reviewer);
    }

    private EngagementResponse decide(Long engagementId, ReviewOutcome outcome, String comments, String reviewer) {
        ReviewRound round = roundRepository.findByEngagementIdAndDecisionIsNull(engagementId)
            .orElseThrow(() -> new BusinessRuleException("Engagement " + engagementId + " is not waiting for review"));
        if (round.getSubmittedBy().equalsIgnoreCase(reviewer)) {
            throw new BusinessRuleException("You submitted this return; someone else has to review it");
        }
        String text = comments == null || comments.isBlank() ? null : comments.trim();
        round.setDecision(outcome);
        round.setReviewedBy(reviewer);
        round.setComments(text);
        round.setDecidedAt(clock.instant());
        EngagementStatus target = outcome == ReviewOutcome.APPROVED ? EngagementStatus.READY_TO_FILE : EngagementStatus.IN_PREP;
        String note = (outcome == ReviewOutcome.APPROVED ? "Review round " + round.getRound() + " approved"
            : "Review round " + round.getRound() + " sent back") + (text == null ? "" : ": " + text);
        log.info("Engagement {} review round {} {}", engagementId, round.getRound(), outcome);
        return engagementService.completeReview(engagementId, target, truncate(note), reviewer);
    }

    /** The history note column holds 500 characters; the full comments stay on the review round. */
    private static String truncate(String note) {
        return note.length() <= 500 ? note : note.substring(0, 497) + "...";
    }

    private static ReviewRoundResponse toResponse(ReviewRound r) {
        return new ReviewRoundResponse(r.getId(), r.getEngagement().getId(), r.getRound(), r.getSubmittedBy(),
            r.getSubmittedAt(), r.getDecision(), r.getReviewedBy(), r.getComments(), r.getDecidedAt());
    }
}
