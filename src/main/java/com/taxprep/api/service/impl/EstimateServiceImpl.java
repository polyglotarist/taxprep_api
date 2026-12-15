package com.taxprep.api.service.impl;

import com.taxprep.api.dto.request.CreateEngagementRequest;
import com.taxprep.api.dto.request.QuoteEstimateRequest;
import com.taxprep.api.dto.request.RequestEstimateRequest;
import com.taxprep.api.dto.response.EstimateResponse;
import com.taxprep.api.dto.response.TaxServiceResponse;
import com.taxprep.api.dto.response.portal.PortalEstimateResponse;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.Client;
import com.taxprep.api.entity.EstimateRequest;
import com.taxprep.api.entity.TaxService;
import com.taxprep.api.enums.EstimateStatus;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.mapper.TaxServiceMapper;
import com.taxprep.api.repository.AppUserRepository;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.repository.EstimateRequestRepository;
import com.taxprep.api.repository.TaxServiceRepository;
import com.taxprep.api.service.EngagementService;
import com.taxprep.api.service.EstimateService;
import com.taxprep.api.service.StaffService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EstimateServiceImpl implements EstimateService {

    /** Days the client has to accept a price. */
    static final int VALID_DAYS = 30;
    /** The IRS allows very late returns, but older ones need a conversation first. */
    static final int OLDEST_YEARS_BACK = 6;

    private final EstimateRequestRepository estimateRepository;
    private final TaxServiceRepository serviceRepository;
    private final EngagementRepository engagementRepository;
    private final AppUserRepository userRepository;
    private final EngagementService engagementService;
    private final StaffService staffService;
    private final TaxServiceMapper serviceMapper;
    private final Clock clock;

    @Override
    public List<TaxServiceResponse> publicServices() {
        return serviceRepository.findByActive(true, Pageable.unpaged(Sort.by("id"))).stream()
            .filter(s -> !s.isExtension())
            .map(serviceMapper::toResponse).toList();
    }

    @Override
    public List<EstimateResponse> open() {
        return estimateRepository.findByStatusInOrderByCreatedAtAscIdAsc(EstimateStatus.open()).stream()
            .map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public EstimateResponse quote(Long id, QuoteEstimateRequest request, String actor) {
        EstimateRequest estimate = findOpen(id);
        AppUser preparer = null;
        if (request.preparerId() != null) {
            preparer = userRepository.findById(request.preparerId())
                .orElseThrow(() -> new ResourceNotFoundException("User", request.preparerId()));
            staffService.checkCanTakeMore(preparer, 1);
        }
        estimate.setPreparer(preparer);
        estimate.setQuotedFee(request.fee());
        estimate.setReply(blankToNull(request.message()));
        estimate.setQuotedBy(actor);
        estimate.setQuotedAt(clock.instant());
        estimate.setValidUntil(today().plusDays(VALID_DAYS));
        estimate.setStatus(EstimateStatus.QUOTED);
        log.info("Estimate {} quoted at {}", id, request.fee());
        return toResponse(estimate);
    }

    @Override
    @Transactional
    public EstimateResponse close(Long id, String reason, String actor) {
        EstimateRequest estimate = findOpen(id);
        estimate.setReply(reason.trim());
        estimate.setQuotedBy(actor);
        estimate.setDecidedAt(clock.instant());
        estimate.setStatus(EstimateStatus.CLOSED);
        log.info("Estimate {} closed by the firm", id);
        return toResponse(estimate);
    }

    @Override
    public List<PortalEstimateResponse> forClient(Client client) {
        return estimateRepository.findByClientIdOrderByIdDesc(client.getId()).stream().map(this::toPortal).toList();
    }

    @Override
    @Transactional
    public PortalEstimateResponse request(Client client, RequestEstimateRequest request) {
        TaxService service = serviceRepository.findById(request.serviceId())
            .orElseThrow(() -> new ResourceNotFoundException("Service", request.serviceId()));
        if (!service.isActive()) {
            throw new BusinessRuleException(service.getName() + " is no longer offered");
        }
        if (service.isExtension()) {
            throw new BusinessRuleException("An extension belongs to a return you already have with us; "
                + "ask your preparer in Messages");
        }
        int year = today().getYear();
        if (request.taxYear() > year || request.taxYear() < year - OLDEST_YEARS_BACK) {
            throw new BusinessRuleException("Pick a tax year from " + (year - OLDEST_YEARS_BACK) + " to " + year);
        }
        if (engagementRepository.existsLive(client.getId(), service.getId(), request.taxYear())) {
            throw new BusinessRuleException("We are already working on your " + request.taxYear() + " "
                + service.getName());
        }
        if (estimateRepository.existsByClientIdAndServiceIdAndTaxYearAndStatusIn(client.getId(), service.getId(),
                request.taxYear(), EstimateStatus.open())) {
            throw new BusinessRuleException("You already asked for this estimate; see it under Your estimates");
        }
        EstimateRequest estimate = new EstimateRequest();
        estimate.setClient(client);
        estimate.setService(service);
        estimate.setTaxYear(request.taxYear());
        estimate.setDetails(blankToNull(request.details()));
        estimate.setStatus(EstimateStatus.NEW);
        EstimateRequest saved = estimateRepository.save(estimate);
        log.info("Estimate {} requested: client {}, {} {}", saved.getId(), client.getId(), service.getCode(),
            request.taxYear());
        return toPortal(saved);
    }

    /** The client agreed to the price: open the engagement at that price and send its letter for signature. */
    @Override
    @Transactional
    public PortalEstimateResponse accept(Client client, Long id, String loginEmail) {
        EstimateRequest estimate = findOwn(client, id);
        if (estimate.getStatus() != EstimateStatus.QUOTED) {
            throw new BusinessRuleException("There is no price to accept on this request");
        }
        if (isExpired(estimate)) {
            throw new BusinessRuleException("This estimate expired; we will send you a new one");
        }
        // The preparer may have filled up or left since the quote: open it unassigned rather than fail the client
        AppUser preparer = estimate.getPreparer();
        Long preparerId = preparer != null && staffService.canTakeMore(preparer, 1) ? preparer.getId() : null;
        long engagementId = engagementService.openFromEstimate(new CreateEngagementRequest(client.getId(),
            estimate.getService().getId(), estimate.getTaxYear(), preparerId, estimate.getDetails()),
            estimate.getQuotedFee(), loginEmail).id();
        estimate.setEngagement(engagementRepository.getReferenceById(engagementId));
        estimate.setDecidedAt(clock.instant());
        estimate.setStatus(EstimateStatus.ACCEPTED);
        log.info("Estimate {} accepted, engagement {}", id, engagementId);
        return toPortal(estimate);
    }

    @Override
    @Transactional
    public PortalEstimateResponse decline(Client client, Long id) {
        EstimateRequest estimate = findOwn(client, id);
        if (!estimate.getStatus().isOpen()) {
            throw new BusinessRuleException("This request is already " + estimate.getStatus());
        }
        estimate.setDecidedAt(clock.instant());
        estimate.setStatus(EstimateStatus.DECLINED);
        log.info("Estimate {} declined by the client", id);
        return toPortal(estimate);
    }

    private EstimateRequest findOpen(Long id) {
        EstimateRequest estimate = estimateRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Estimate request", id));
        if (!estimate.getStatus().isOpen()) {
            throw new BusinessRuleException("This request is already " + estimate.getStatus());
        }
        return estimate;
    }

    private EstimateRequest findOwn(Client client, Long id) {
        return estimateRepository.findById(id)
            .filter(e -> e.getClient().getId().equals(client.getId()))
            .orElseThrow(() -> new ResourceNotFoundException("Estimate request", id));
    }

    private boolean isExpired(EstimateRequest e) {
        return e.getStatus() == EstimateStatus.QUOTED && today().isAfter(e.getValidUntil());
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    private EstimateResponse toResponse(EstimateRequest e) {
        Client c = e.getClient();
        TaxService s = e.getService();
        return new EstimateResponse(e.getId(), c.getId(), c.displayName(), c.getEmail(), c.getPhone(), s.getId(),
            s.getCode(), s.getName(), s.getBaseFee(), e.getTaxYear(), e.getDetails(), e.getStatus(), e.getQuotedFee(),
            e.getReply(), e.getPreparer() == null ? null : e.getPreparer().getId(),
            e.getPreparer() == null ? null : e.getPreparer().displayName(), e.getValidUntil(), isExpired(e),
            e.getCreatedAt(), e.getEngagement() == null ? null : e.getEngagement().getId());
    }

    private PortalEstimateResponse toPortal(EstimateRequest e) {
        TaxService s = e.getService();
        return new PortalEstimateResponse(e.getId(), s.getCode(), s.getName(), s.getBaseFee(), e.getTaxYear(),
            e.getDetails(), e.getStatus(), e.getQuotedFee(), e.getReply(),
            e.getPreparer() == null ? null : e.getPreparer().displayName(), e.getValidUntil(), isExpired(e),
            e.getCreatedAt(), e.getEngagement() == null ? null : e.getEngagement().getId());
    }
}
