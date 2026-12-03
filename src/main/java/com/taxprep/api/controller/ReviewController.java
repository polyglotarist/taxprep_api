package com.taxprep.api.controller;

import com.taxprep.api.dto.request.ReviewDecisionRequest;
import com.taxprep.api.dto.response.EngagementResponse;
import com.taxprep.api.dto.response.ReviewQueueItem;
import com.taxprep.api.dto.response.ReviewRoundResponse;
import com.taxprep.api.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Review", description = "Second-person review before a return is filed")
@PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER','REVIEWER')")
public class ReviewController {

    private final ReviewService reviewService;

    @GetMapping("/reviews/queue")
    @Operation(summary = "Returns waiting for review, most urgent due date first")
    public List<ReviewQueueItem> queue() {
        return reviewService.queue();
    }

    @GetMapping("/engagements/{id}/reviews")
    @Operation(summary = "Every review round of an engagement with the reviewer's comments")
    public List<ReviewRoundResponse> rounds(@PathVariable Long id) {
        return reviewService.rounds(id);
    }

    @PostMapping("/engagements/{id}/review/approve")
    @PreAuthorize("hasAnyRole('ADMIN','REVIEWER')")
    @Operation(summary = "Approve the open review round: the return becomes ready to file")
    public EngagementResponse approve(@PathVariable Long id, @Valid @RequestBody(required = false) ReviewDecisionRequest request,
                                      @Parameter(hidden = true) Authentication auth) {
        return reviewService.approve(id, request == null ? null : request.comments(), auth.getName());
    }

    @PostMapping("/engagements/{id}/review/send-back")
    @PreAuthorize("hasAnyRole('ADMIN','REVIEWER')")
    @Operation(summary = "Send the return back to preparation with comments")
    public EngagementResponse sendBack(@PathVariable Long id, @Valid @RequestBody ReviewDecisionRequest request,
                                       @Parameter(hidden = true) Authentication auth) {
        return reviewService.sendBack(id, request.comments(), auth.getName());
    }
}
