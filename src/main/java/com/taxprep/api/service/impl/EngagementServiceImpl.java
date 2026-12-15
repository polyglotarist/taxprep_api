package com.taxprep.api.service.impl;

import java.math.BigDecimal;
import com.taxprep.api.service.InvoiceService;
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
import java.time.LocalDate;
import java.time.Year;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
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
    private final InvoiceService invoiceService;
    private final EngagementMapper mapper;
    private final Clock clock;

    @Override
    @Transactional
    public EngagementResponse create(CreateEngagementRequest request, String actor) {
        return mapper.toResponse(open(request, null, actor));
    }

    @Override
    @Transactional
    public EngagementResponse openFromEstimate(CreateEngagementRequest request, BigDecimal fee, String actor) {
        Engagement engagement = open(request, fee, actor);
        return move(engagement, EngagementStatus.LETTER_SENT, "Estimate accepted by the client; engagement letter sent", actor);
    }

    /** @param agreedFee the price the client accepted, or null for the catalog price */
    private Engagement open(CreateEngagementRequest request, BigDecimal agreedFee, String actor) {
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
        Engagement extended = null;
        if (EXTENSION_FOR.containsKey(service.getCode())) {
            extended = extendedReturn(request, client, service);
        } else if (request.extendsEngagementId() != null) {
            throw new BusinessRuleException("Only extension services (Form 4868, Form 7004) extend another return");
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
        engagement.setQuotedFee(agreedFee != null ? agreedFee : service.getBaseFee());
        engagement.setNotes(request.notes());
        engagement.setDueDate(dueDates.dueDate(service.getCode(), service.getCategory().getCode(),
            request.taxYear(), false));
        if (extended != null) {
            // The extension itself must be filed by the return's original deadline
            engagement.setExtendsEngagement(extended);
            engagement.setDueDate(originalDueDate(extended));
        }
        if (request.preparerId() != null) {
            engagement.setPreparer(findPreparer(request.preparerId()));
        }

        Engagement saved = engagementRepository.save(engagement);
        record(saved.getId(), null, EngagementStatus.DRAFT, actor, "Engagement opened");
        documentService.createChecklist(saved);
        log.info("Engagement {} created: client {}, {} {}", saved.getId(), client.getId(), service.getCode(),
            request.taxYear());
        return saved;
    }

    @Override
    public EngagementResponse getById(Long id) {
        EngagementResponse r = mapper.toResponse(find(id));
        return engagementRepository.findFirstByExtendsEngagementIdAndStatusNot(id, EngagementStatus.CANCELED)
            .map(ext -> new EngagementResponse(r.id(), r.clientId(), r.clientName(), r.serviceId(), r.serviceCode(),
                r.serviceName(), r.taxYear(), r.preparerId(), r.preparerEmail(), r.preparerName(), r.status(),
                r.allowedNextStatuses(), r.extensionFiled(), r.dueDate(), r.quotedFee(), r.notes(), r.signedAt(),
                r.filedAt(), r.createdAt(), r.originalDueDate(), r.extendsEngagementId(), r.extendsLabel(),
                ext.getId(), ext.getService().getCode() + " · " + ext.getStatus(),
                r.resultAmount(), r.needsReturnSignature(), r.returnSignedAt(), r.returnSignedBy()))
            .orElse(r);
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
        boolean needsSignature = engagement.getService().needsReturnSignature();
        if (target == EngagementStatus.IN_REVIEW && needsSignature && engagement.getResultAmount() == null) {
            throw new BusinessRuleException("Enter the result of the return (refund or tax owed) before sending it to review");
        }
        if (target == EngagementStatus.FILED && needsSignature && engagement.getReturnSignedAt() == null) {
            throw new BusinessRuleException("The client has to sign the return before it can be filed");
        }
        if (target == EngagementStatus.IN_PREP) {
            // Whatever changes now, the client has to approve the new version
            engagement.setReturnSignedAt(null);
            engagement.setReturnSignedBy(null);
        }
        engagement.setStatus(target);
        Instant now = clock.instant();
        if (target == EngagementStatus.SIGNED) {
            engagement.setSignedAt(now);
        }
        if (target == EngagementStatus.FILED) {
            engagement.setFiledAt(now);
            invoiceService.issueForFiledWork(engagement);
        }
        Engagement extended = engagement.getExtendsEngagement();
        if (extended != null && target == EngagementStatus.FILED) {
            requireBeforeOriginalDeadline(extended);
            applyExtension(extended, true, actor, "Extension filed (" + engagement.getService().getCode()
                + ", engagement " + id + ")");
        }
        if (extended != null && target == EngagementStatus.REJECTED && extended.isExtensionFiled()) {
            applyExtension(extended, false, actor, "Extension rejected by the IRS (engagement " + id + "): original deadline applies");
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
    public EngagementResponse setResult(Long id, BigDecimal amount) {
        Engagement engagement = find(id);
        if (!engagement.getService().needsReturnSignature()) {
            throw new BusinessRuleException("Service " + engagement.getService().getCode() + " has no refund or tax owed");
        }
        if (engagement.getStatus() != EngagementStatus.IN_PREP) {
            throw new BusinessRuleException("The result can only change while the return is in preparation");
        }
        engagement.setResultAmount(amount);
        log.info("Engagement {} result entered", id);
        return mapper.toResponse(engagement);
    }

    @Override
    @Transactional
    public EngagementResponse signReturn(Long id, String note, String actor) {
        Engagement engagement = find(id);
        if (engagement.getStatus() != EngagementStatus.READY_TO_FILE || !engagement.getService().needsReturnSignature()) {
            throw new BusinessRuleException("There is no finished return waiting for a signature");
        }
        if (engagement.getReturnSignedAt() != null) {
            throw new BusinessRuleException("This return is already signed");
        }
        engagement.setReturnSignedAt(clock.instant());
        engagement.setReturnSignedBy(actor);
        record(id, engagement.getStatus(), engagement.getStatus(), actor, note);
        log.info("Engagement {} return signed", id);
        return mapper.toResponse(engagement);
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
        if (extensionFiled && !engagement.isExtensionFiled()) {
            requireBeforeOriginalDeadline(engagement);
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

    /** Which returns each extension service can extend. */
    private static final Map<String, Set<String>> EXTENSION_FOR = Map.of(
        "4868", Set.of("1040", "1040-SC"),
        "7004", Set.of("1120", "1120-S", "1065"));

    private Engagement extendedReturn(CreateEngagementRequest request, Client client, TaxService service) {
        if (request.extendsEngagementId() == null) {
            throw new BusinessRuleException("Pick the return that Form " + service.getCode() + " extends");
        }
        Engagement target = engagementRepository.findById(request.extendsEngagementId())
            .orElseThrow(() -> new ResourceNotFoundException("Engagement", request.extendsEngagementId()));
        if (!target.getClient().getId().equals(client.getId()) || !target.getTaxYear().equals(request.taxYear())) {
            throw new BusinessRuleException("The extension must be for the same client and tax year as the return");
        }
        if (!EXTENSION_FOR.get(service.getCode()).contains(target.getService().getCode())) {
            throw new BusinessRuleException("Form " + service.getCode() + " can't extend a " + target.getService().getCode()
                + "; it covers " + String.join(", ", new java.util.TreeSet<>(EXTENSION_FOR.get(service.getCode()))));
        }
        if (target.getStatus().isClosedForFiling()) {
            throw new BusinessRuleException("That return is already " + target.getStatus());
        }
        if (engagementRepository.findFirstByExtendsEngagementIdAndStatusNot(target.getId(), EngagementStatus.CANCELED).isPresent()) {
            throw new BusinessRuleException("That return already has an extension engagement");
        }
        requireBeforeOriginalDeadline(target);
        return target;
    }

    /** An extension has to be filed by the return's original due date. */
    private void requireBeforeOriginalDeadline(Engagement ret) {
        LocalDate original = originalDueDate(ret);
        if (original != null && LocalDate.now(clock).isAfter(original)) {
            throw new BusinessRuleException("Too late for an extension: it had to be filed by the original deadline, "
                + original.format(java.time.format.DateTimeFormatter.ofPattern("MMMM d, yyyy", java.util.Locale.US)));
        }
    }

    private LocalDate originalDueDate(Engagement e) {
        return dueDates.dueDate(e.getService().getCode(), e.getService().getCategory().getCode(), e.getTaxYear(), false);
    }

    /** Sets or clears the extension on a return because its extension engagement was filed or rejected. */
    private void applyExtension(Engagement ret, boolean on, String actor, String note) {
        if (ret.getStatus().isClosedForFiling()) {
            return;
        }
        ret.setExtensionFiled(on);
        ret.setDueDate(dueDates.dueDate(ret.getService().getCode(), ret.getService().getCategory().getCode(),
            ret.getTaxYear(), on));
        record(ret.getId(), ret.getStatus(), ret.getStatus(), actor, note + "; due " + ret.getDueDate());
        log.info("Engagement {} extension {} via its extension engagement, due {}", ret.getId(), on, ret.getDueDate());
    }

    private Engagement find(Long id) {
        return engagementRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Engagement", id));
    }
}
