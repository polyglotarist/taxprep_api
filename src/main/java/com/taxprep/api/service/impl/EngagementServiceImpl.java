package com.taxprep.api.service.impl;

import com.taxprep.api.dto.request.CreateEngagementRequest;
import com.taxprep.api.dto.response.EngagementResponse;
import com.taxprep.api.dto.response.StatusChangeResponse;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.Client;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.EngagementStatusChange;
import com.taxprep.api.entity.ReviewRound;
import com.taxprep.api.entity.TaxService;
import com.taxprep.api.enums.DocumentStatus;
import com.taxprep.api.enums.EngagementStatus;
import com.taxprep.api.enums.Role;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.mapper.EngagementMapper;
import com.taxprep.api.repository.AppUserRepository;
import com.taxprep.api.repository.ClientRepository;
import com.taxprep.api.repository.EngagementDocumentRepository;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.repository.EngagementStatusChangeRepository;
import com.taxprep.api.repository.ReviewRoundRepository;
import com.taxprep.api.repository.TaxServiceRepository;
import com.taxprep.api.service.DocumentService;
import com.taxprep.api.service.DueDateCalculator;
import com.taxprep.api.service.EngagementService;
import com.taxprep.api.service.StaffService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.Year;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EngagementServiceImpl implements EngagementService {

    private static final Set<DocumentStatus> DONE = EnumSet.of(DocumentStatus.ACCEPTED, DocumentStatus.WAIVED);

    private final EngagementRepository engagementRepository;
    private final EngagementStatusChangeRepository historyRepository;
    private final ClientRepository clientRepository;
    private final TaxServiceRepository serviceRepository;
    private final AppUserRepository userRepository;
    private final EngagementDocumentRepository documentRepository;
    private final DocumentService documentService;
    private final DueDateCalculator dueDates;
    private final StaffService staffService;
    private final ReviewRoundRepository reviewRoundRepository;
    private final EngagementMapper mapper;
    private final Clock clock;

    @Override
    @Transactional
    public EngagementResponse create(CreateEngagementRequest request, String actor) {
        Client client = clientRepository.findById(request.clientId())
            .orElseThrow(() -> new ResourceNotFoundException("Client", request.clientId()));
        TaxService service = serviceRepository.findById(request.serviceId())
            .orElseThrow(() -> new ResourceNotFoundException("Service", request.serviceId()));

        if (client.isAnonymised()) {
            throw new BusinessRuleException("Client " + client.getId() + " is anonymised");
        }
        if (!service.isActive()) {
            throw new BusinessRuleException("Service " + service.getCode() + " is no longer offered");
        }
        int currentYear = Year.now(clock).getValue();
        if (request.taxYear() > currentYear) {
            throw new BusinessRuleException("Tax year " + request.taxYear() + " has not started yet");
        }
        if (engagementRepository.existsLive(client.getId(), service.getId(), request.taxYear())) {
            throw new BusinessRuleException("Client " + client.getId() + " already has a " + service.getCode()
                + " engagement for " + request.taxYear());
        }

        Engagement engagement = new Engagement();
        engagement.setClient(client);
        engagement.setService(service);
        engagement.setTaxYear(request.taxYear());
        engagement.setStatus(EngagementStatus.DRAFT);
        engagement.setQuotedFee(service.getBaseFee());
        engagement.setNotes(request.notes());
        engagement.setDueDate(dueDates.dueDate(service.getCode(), service.getCategory().getCode(),
            request.taxYear(), false));
        if (request.preparerId() != null) {
            engagement.setPreparer(findPreparer(request.preparerId()));
        }

        Engagement saved = engagementRepository.save(engagement);
        record(saved.getId(), null, EngagementStatus.DRAFT, actor, "Engagement opened");
        documentService.createChecklist(saved);
        log.info("Engagement {} created: client {}, {} {}", saved.getId(), client.getId(), service.getCode(),
            request.taxYear());
        return mapper.toResponse(saved);
    }

    @Override
    public EngagementResponse getById(Long id) {
        return mapper.toResponse(find(id));
    }

    @Override
    public Page<EngagementResponse> search(EngagementStatus status, Long clientId, Long preparerId, Short taxYear,
                                           Pageable pageable) {
        return engagementRepository.search(status, clientId, preparerId, taxYear, pageable).map(mapper::toResponse);
    }

    @Override
    @Transactional
    public EngagementResponse changeStatus(Long id, EngagementStatus target, String note, String actor) {
        Engagement engagement = find(id);
        if (engagement.getStatus() == EngagementStatus.IN_REVIEW && target != EngagementStatus.CANCELED) {
            throw new BusinessRuleException("A return in review leaves review only when a reviewer approves it or sends it back");
        }
        return move(engagement, target, note, actor);
    }

    @Override
    @Transactional
    public EngagementResponse completeReview(Long id, EngagementStatus target, String note, String actor) {
        Engagement engagement = find(id);
        if (engagement.getStatus() != EngagementStatus.IN_REVIEW
                || (target != EngagementStatus.READY_TO_FILE && target != EngagementStatus.IN_PREP)) {
            throw new BusinessRuleException("Engagement " + id + " is not in review");
        }
        return move(engagement, target, note, actor);
    }

    private EngagementResponse move(Engagement engagement, EngagementStatus target, String note, String actor) {
        Long id = engagement.getId();
        EngagementStatus from = engagement.getStatus();
        if (!from.canMoveTo(target)) {
            throw new BusinessRuleException("Engagement " + id + " cannot move from " + from + " to " + target
                + "; allowed: " + from.next());
        }
        if (target == EngagementStatus.IN_PREP && engagement.getPreparer() == null) {
            throw new BusinessRuleException("Assign a preparer before starting preparation");
        }
        if (from == EngagementStatus.AWAITING_DOCS && target == EngagementStatus.IN_PREP) {
            long open = documentRepository.countOpenRequired(id, DONE);
            if (open > 0) {
                throw new BusinessRuleException(open + " required document(s) are not accepted or waived yet");
            }
        }
        engagement.setStatus(target);
        Instant now = clock.instant();
        if (target == EngagementStatus.SIGNED) {
            engagement.setSignedAt(now);
        }
        if (target == EngagementStatus.FILED) {
            engagement.setFiledAt(now);
        }
        if (target == EngagementStatus.IN_REVIEW) {
            openReviewRound(engagement, actor, now);
        }
        if (from == EngagementStatus.IN_REVIEW && target == EngagementStatus.CANCELED) {
            reviewRoundRepository.findByEngagementIdAndDecisionIsNull(id).ifPresent(reviewRoundRepository::delete);
        }
        record(id, from, target, actor, note);
        log.info("Engagement {} {} -> {}", id, from, target);
        return mapper.toResponse(engagement);
    }

    private void openReviewRound(Engagement engagement, String actor, Instant now) {
        ReviewRound round = new ReviewRound();
        round.setEngagement(engagement);
        round.setRound(reviewRoundRepository.countByEngagementId(engagement.getId()) + 1);
        round.setSubmittedBy(actor);
        round.setSubmittedAt(now);
        reviewRoundRepository.save(round);
    }

    @Override
    @Transactional
    public EngagementResponse assignPreparer(Long id, Long preparerId) {
        Engagement engagement = find(id);
        if (engagement.getStatus().isClosedForFiling()) {
            throw new BusinessRuleException("Engagement " + id + " is " + engagement.getStatus());
        }
        if (engagement.getPreparer() != null && engagement.getPreparer().getId().equals(preparerId)) {
            return mapper.toResponse(engagement);
        }
        engagement.setPreparer(findPreparer(preparerId));
        log.info("Engagement {} assigned to user {}", id, preparerId);
        return mapper.toResponse(engagement);
    }

    @Override
    @Transactional
    public EngagementResponse setExtension(Long id, boolean extensionFiled) {
        Engagement engagement = find(id);
        if (engagement.getStatus().isClosedForFiling()) {
            throw new BusinessRuleException("Engagement " + id + " is " + engagement.getStatus());
        }
        TaxService service = engagement.getService();
        if ("ADV".equals(service.getCategory().getCode())) {
            throw new BusinessRuleException("Service " + service.getCode() + " has no filing deadline to extend");
        }
        engagement.setExtensionFiled(extensionFiled);
        engagement.setDueDate(dueDates.dueDate(service.getCode(), service.getCategory().getCode(),
            engagement.getTaxYear(), extensionFiled));
        log.info("Engagement {} extension {}, due {}", id, extensionFiled, engagement.getDueDate());
        return mapper.toResponse(engagement);
    }

    @Override
    public List<StatusChangeResponse> history(Long id) {
        find(id);
        return historyRepository.findByEngagementIdOrderByChangedAtAscIdAsc(id).stream()
            .map(mapper::toResponse).toList();
    }

    private void record(Long engagementId, EngagementStatus from, EngagementStatus to, String actor, String note) {
        EngagementStatusChange change = new EngagementStatusChange();
        change.setEngagementId(engagementId);
        change.setFromStatus(from);
        change.setToStatus(to);
        change.setChangedBy(actor);
        change.setNote(note);
        change.setChangedAt(clock.instant());
        historyRepository.save(change);
    }

    /** The user must be an enabled preparer with room for one more open return. */
    private AppUser findPreparer(Long userId) {
        AppUser user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User", userId));
        staffService.checkCanTakeMore(user, 1);
        return user;
    }

    private Engagement find(Long id) {
        return engagementRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Engagement", id));
    }
}
