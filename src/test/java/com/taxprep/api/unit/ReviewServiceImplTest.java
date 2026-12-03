package com.taxprep.api.unit;

import com.taxprep.api.dto.response.ReviewQueueItem;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.Client;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.ReviewRound;
import com.taxprep.api.entity.TaxService;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.enums.EngagementStatus;
import com.taxprep.api.enums.ReviewOutcome;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.repository.ReviewRoundRepository;
import com.taxprep.api.service.EngagementService;
import com.taxprep.api.service.impl.ReviewServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceImplTest {

    static final Instant NOW = Instant.parse("2027-03-01T15:00:00Z");

    @Mock ReviewRoundRepository roundRepository;
    @Mock EngagementRepository engagementRepository;
    @Mock EngagementService engagementService;
    ReviewServiceImpl service;
    ReviewRound open;

    @BeforeEach
    void setUp() {
        service = new ReviewServiceImpl(roundRepository, engagementRepository, engagementService, Clock.fixed(NOW, ZoneOffset.UTC));
        Client maria = new Client();
        maria.setClientType(ClientType.INDIVIDUAL);
        maria.setFirstName("Maria");
        maria.setLastName("Lopez");
        TaxService form1040 = new TaxService();
        form1040.setCode("1040");
        AppUser sam = new AppUser();
        sam.setEmail("preparer@taxprep.test");
        sam.setFullName("Sam Rivera");
        Engagement e = new Engagement();
        e.setId(10L);
        e.setClient(maria);
        e.setService(form1040);
        e.setTaxYear((short) 2026);
        e.setDueDate(LocalDate.of(2027, 4, 15));
        e.setPreparer(sam);
        e.setStatus(EngagementStatus.IN_REVIEW);
        open = new ReviewRound();
        open.setEngagement(e);
        open.setRound(2);
        open.setSubmittedBy("preparer@taxprep.test");
        open.setSubmittedAt(NOW.minusSeconds(3600));
    }

    @Test
    void queue_showsWhoIsWaitingAndSince() {
        when(roundRepository.queue()).thenReturn(List.of(open));

        ReviewQueueItem item = service.queue().getFirst();

        assertThat(item.clientName()).isEqualTo("Maria Lopez");
        assertThat(item.preparerName()).isEqualTo("Sam Rivera");
        assertThat(item.round()).isEqualTo(2);
        assertThat(item.dueDate()).isEqualTo(LocalDate.of(2027, 4, 15));
    }

    @Test
    void approve_closesTheRoundAndMovesToReadyToFile() {
        when(roundRepository.findByEngagementIdAndDecisionIsNull(10L)).thenReturn(Optional.of(open));

        service.approve(10L, " Nice work ", "reviewer@taxprep.test");

        assertThat(open.getDecision()).isEqualTo(ReviewOutcome.APPROVED);
        assertThat(open.getReviewedBy()).isEqualTo("reviewer@taxprep.test");
        assertThat(open.getComments()).isEqualTo("Nice work");
        assertThat(open.getDecidedAt()).isEqualTo(NOW);
        verify(engagementService).completeReview(10L, EngagementStatus.READY_TO_FILE,
            "Review round 2 approved: Nice work", "reviewer@taxprep.test");
    }

    @Test
    void sendBack_needsComments() {
        assertThatThrownBy(() -> service.sendBack(10L, "  ", "reviewer@taxprep.test"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("what to fix");
        verify(engagementService, never()).completeReview(any(), any(), any(), any());
    }

    @Test
    void sendBack_returnsToPreparationWithTheComments() {
        when(roundRepository.findByEngagementIdAndDecisionIsNull(10L)).thenReturn(Optional.of(open));

        service.sendBack(10L, "Wrong filing status", "reviewer@taxprep.test");

        assertThat(open.getDecision()).isEqualTo(ReviewOutcome.RETURNED);
        verify(engagementService).completeReview(10L, EngagementStatus.IN_PREP,
            "Review round 2 sent back: Wrong filing status", "reviewer@taxprep.test");
    }

    @Test
    void longComments_areShortenedForTheHistoryOnly() {
        when(roundRepository.findByEngagementIdAndDecisionIsNull(10L)).thenReturn(Optional.of(open));
        String longText = "x".repeat(1500);

        service.sendBack(10L, longText, "reviewer@taxprep.test");

        assertThat(open.getComments()).hasSize(1500);
        verify(engagementService).completeReview(eq(10L), eq(EngagementStatus.IN_PREP),
            org.mockito.ArgumentMatchers.argThat(note -> note.length() == 500 && note.endsWith("...")), anyString());
    }

    @Test
    void theSubmitterCannotReviewTheirOwnReturn() {
        when(roundRepository.findByEngagementIdAndDecisionIsNull(10L)).thenReturn(Optional.of(open));

        assertThatThrownBy(() -> service.approve(10L, null, "PREPARER@taxprep.test"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("someone else");
    }

    @Test
    void approve_whenNothingIsWaiting_throws409() {
        when(roundRepository.findByEngagementIdAndDecisionIsNull(10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.approve(10L, null, "reviewer@taxprep.test"))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void rounds_forUnknownEngagement_throws404() {
        when(engagementRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.rounds(99L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rounds_listsTheHistory() {
        when(engagementRepository.existsById(10L)).thenReturn(true);
        when(roundRepository.findByEngagementIdOrderByRoundAsc(10L)).thenReturn(List.of(open));

        assertThat(service.rounds(10L)).singleElement().satisfies(r -> assertThat(r.round()).isEqualTo(2));
    }
}
