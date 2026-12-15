package com.taxprep.api.service.impl;

import com.taxprep.api.dto.request.RequestEstimateRequest;
import com.taxprep.api.dto.response.portal.PortalEstimateResponse;
import com.taxprep.api.enums.TestCard;
import com.taxprep.api.repository.InvoiceRepository;
import com.taxprep.api.service.EstimateService;
import com.taxprep.api.dto.response.ChecklistResponse;
import com.taxprep.api.dto.response.DocumentResponse;
import com.taxprep.api.dto.response.InvoiceResponse;
import com.taxprep.api.dto.response.portal.PortalDocumentResponse;
import com.taxprep.api.dto.response.portal.PortalEngagementResponse;
import com.taxprep.api.dto.response.portal.PortalInvoiceResponse;
import com.taxprep.api.dto.response.portal.PortalProfileResponse;
import com.taxprep.api.entity.Client;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.EngagementDocument;
import com.taxprep.api.enums.EngagementStatus;
import com.taxprep.api.enums.InvoiceStatus;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.mapper.ClientMapper;
import com.taxprep.api.repository.ClientRepository;
import com.taxprep.api.repository.EngagementDocumentRepository;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.service.DocumentService;
import com.taxprep.api.service.EngagementService;
import com.taxprep.api.service.InvoiceService;
import com.taxprep.api.service.MessageService;
import com.taxprep.api.service.AppointmentService;
import com.taxprep.api.repository.AppointmentRepository;
import com.taxprep.api.entity.Appointment;
import com.taxprep.api.dto.response.portal.PortalAppointmentResponse;
import com.taxprep.api.dto.response.MessageResponse;
import com.taxprep.api.service.PortalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PortalServiceImpl implements PortalService {

    private static final Set<InvoiceStatus> VISIBLE_INVOICES = EnumSet.of(InvoiceStatus.ISSUED, InvoiceStatus.PAID);

    private final ClientRepository clientRepository;
    private final EngagementRepository engagementRepository;
    private final EngagementDocumentRepository documentRepository;
    private final EngagementService engagementService;
    private final DocumentService documentService;
    private final InvoiceService invoiceService;
    private final MessageService messageService;
    private final AppointmentService appointmentService;
    private final AppointmentRepository appointmentRepository;
    private final EstimateService estimateService;
    private final InvoiceRepository invoiceRepository;
    private final ClientMapper clientMapper;

    @Override
    public PortalProfileResponse me(String loginEmail) {
        Client c = me0(loginEmail);
        return new PortalProfileResponse(c.displayName(), c.getFirstName(), c.getLastName(), c.getEmail(), c.getPhone(),
            c.getStreet(), c.getCity(), c.getState(), c.getZip(), clientMapper.maskTaxId(c));
    }

    @Override
    public List<PortalEngagementResponse> engagements(String loginEmail) {
        Client me = me0(loginEmail);
        return engagementRepository.search(null, me.getId(), null, null, Pageable.unpaged(Sort.by("id"))).stream()
            .filter(e -> e.getStatus() != EngagementStatus.CANCELED)
            .sorted(Comparator.comparing(Engagement::getTaxYear).reversed().thenComparing(Engagement::getId))
            .map(this::toPortal)
            .toList();
    }

    @Override
    @Transactional
    public PortalEngagementResponse signLetter(String loginEmail, Long engagementId, String fullName) {
        Client me = me0(loginEmail);
        Engagement engagement = ownEngagement(me, engagementId);
        if (engagement.getStatus() != EngagementStatus.LETTER_SENT) {
            throw new BusinessRuleException("There is no engagement letter waiting for your signature");
        }
        requireOwnName(me, fullName);
        engagementService.changeStatus(engagementId, EngagementStatus.SIGNED,
            "Engagement letter signed electronically by " + me.getFirstName() + " " + me.getLastName(), loginEmail);
        log.info("Client {} signed the letter for engagement {}", me.getId(), engagementId);
        return toPortal(engagementRepository.findById(engagementId).orElseThrow());
    }

    @Override
    @Transactional
    public PortalEngagementResponse signReturn(String loginEmail, Long engagementId, String fullName) {
        Client me = me0(loginEmail);
        Engagement engagement = ownEngagement(me, engagementId);
        requireOwnName(me, fullName);
        engagementService.signReturn(engagementId,
            "Return signed electronically by " + me.getFirstName() + " " + me.getLastName(), loginEmail);
        return toPortal(engagement);
    }

    @Override
    public List<PortalEstimateResponse> estimates(String loginEmail) {
        return estimateService.forClient(me0(loginEmail));
    }

    @Override
    @Transactional
    public PortalEstimateResponse requestEstimate(String loginEmail, RequestEstimateRequest request) {
        return estimateService.request(me0(loginEmail), request);
    }

    @Override
    @Transactional
    public PortalEstimateResponse acceptEstimate(String loginEmail, Long estimateId) {
        return estimateService.accept(me0(loginEmail), estimateId, loginEmail);
    }

    @Override
    @Transactional
    public PortalEstimateResponse declineEstimate(String loginEmail, Long estimateId) {
        return estimateService.decline(me0(loginEmail), estimateId);
    }

    @Override
    @Transactional
    public PortalInvoiceResponse pay(String loginEmail, Long invoiceId, TestCard card) {
        Client me = me0(loginEmail);
        // Checked without loading the invoice: payOnline must read it fresh, under a lock
        if (!invoiceRepository.existsByIdAndEngagementClientId(invoiceId, me.getId())) {
            throw new ResourceNotFoundException("Invoice", invoiceId);
        }
        return toPortal(invoiceService.payOnline(invoiceId, card, loginEmail));
    }

    @Override
    public List<PortalDocumentResponse> documents(String loginEmail, Long engagementId) {
        ownEngagement(me0(loginEmail), engagementId);
        return documentService.checklist(engagementId).items().stream().map(PortalServiceImpl::toPortal).toList();
    }

    @Override
    @Transactional
    public PortalDocumentResponse upload(String loginEmail, Long documentId, MultipartFile file) {
        ownDocument(me0(loginEmail), documentId);
        return toPortal(documentService.upload(documentId, file, loginEmail));
    }

    @Override
    public DocumentService.StoredFile download(String loginEmail, Long documentId) {
        ownDocument(me0(loginEmail), documentId);
        return documentService.download(documentId);
    }

    @Override
    public List<PortalInvoiceResponse> invoices(String loginEmail) {
        Client me = me0(loginEmail);
        return invoiceService.search(null, me.getId(), null, Pageable.unpaged(Sort.by(Sort.Direction.DESC, "id"))).stream()
            .filter(i -> VISIBLE_INVOICES.contains(i.status()))
            .map(PortalServiceImpl::toPortal)
            .toList();
    }

    @Override
    @Transactional
    public List<MessageResponse> messages(String loginEmail, Long engagementId) {
        ownEngagement(me0(loginEmail), engagementId);
        return messageService.clientThread(engagementId);
    }

    @Override
    @Transactional
    public MessageResponse sendMessage(String loginEmail, Long engagementId, String body) {
        Client me = me0(loginEmail);
        ownEngagement(me, engagementId);
        return messageService.clientSend(engagementId, body, loginEmail, me.displayName());
    }

    @Override
    public List<PortalAppointmentResponse> appointments(String loginEmail) {
        return appointmentService.upcomingForClient(me0(loginEmail).getId()).stream()
            .map(PortalServiceImpl::toPortal).toList();
    }

    @Override
    public List<java.time.Instant> slots(String loginEmail, Long engagementId, java.time.LocalDate date, int minutes) {
        Engagement e = ownEngagement(me0(loginEmail), engagementId);
        if (e.getPreparer() == null) {
            return List.of();
        }
        return appointmentService.freeSlots(e.getPreparer().getId(), date, minutes);
    }

    @Override
    @Transactional
    public PortalAppointmentResponse book(String loginEmail, Long engagementId, java.time.Instant startsAt, int minutes, String topic) {
        Client me = me0(loginEmail);
        Engagement e = ownEngagement(me, engagementId);
        return toPortal(appointmentService.bookForClient(me, e, startsAt, minutes, topic, loginEmail));
    }

    @Override
    @Transactional
    public PortalAppointmentResponse cancelAppointment(String loginEmail, Long appointmentId) {
        Client me = me0(loginEmail);
        Appointment a = appointmentRepository.findById(appointmentId)
            .filter(x -> x.getClient().getId().equals(me.getId()))
            .orElseThrow(() -> new ResourceNotFoundException("Appointment", appointmentId));
        appointmentService.cancelForClient(a, loginEmail);
        return toPortal(a);
    }

    private static PortalAppointmentResponse toPortal(Appointment a) {
        Engagement e = a.getEngagement();
        return new PortalAppointmentResponse(a.getId(), a.getPreparer().displayName(),
            e == null ? null : e.getTaxYear() + " · " + e.getService().getName(),
            a.getStartsAt(), a.getEndsAt(), a.getTopic(), a.getStatus());
    }

    /** The signed-in client. A CLIENT login that isn't linked (or was turned off) gets nothing. */
    private Client me0(String loginEmail) {
        return clientRepository.findByPortalUserEmailAndPortalUserEnabledTrue(loginEmail)
            .filter(c -> !c.isAnonymised())
            .orElseThrow(() -> new AccessDeniedException("This login is not linked to a client"));
    }

    /** Someone else's engagement is "not found", so the portal never confirms that it exists. */
    private Engagement ownEngagement(Client me, Long engagementId) {
        return engagementRepository.findById(engagementId)
            .filter(e -> e.getClient().getId().equals(me.getId()))
            .orElseThrow(() -> new ResourceNotFoundException("Engagement", engagementId));
    }

    private EngagementDocument ownDocument(Client me, Long documentId) {
        return documentRepository.findById(documentId)
            .filter(d -> d.getEngagement().getClient().getId().equals(me.getId()))
            .orElseThrow(() -> new ResourceNotFoundException("Document", documentId));
    }

    private PortalEngagementResponse toPortal(Engagement e) {
        ChecklistResponse checklist = documentService.checklist(e.getId());
        boolean reviewed = EnumSet.of(EngagementStatus.READY_TO_FILE, EngagementStatus.FILED, EngagementStatus.ACCEPTED)
            .contains(e.getStatus());
        return new PortalEngagementResponse(e.getId(), e.getService().getCode(), e.getService().getName(), e.getTaxYear(),
            e.getStatus(), e.getDueDate(), e.isExtensionFiled(), e.getQuotedFee(),
            checklist.requiredCount(), checklist.requiredDone(),
            (int) checklist.items().stream().filter(d -> d.required() && d.status().acceptsUpload()).count(),
            messageService.unreadForClient(e.getId()),
            reviewed ? e.getResultAmount() : null,
            e.getStatus() == EngagementStatus.READY_TO_FILE && e.getService().needsReturnSignature()
                && e.getReturnSignedAt() == null,
            e.getReturnSignedAt());
    }

    private static PortalDocumentResponse toPortal(DocumentResponse d) {
        return new PortalDocumentResponse(d.id(), d.documentType(), d.description(), d.required(), d.status(),
            d.rejectionReason(), d.fileName(), d.sizeBytes(), d.uploadedAt());
    }

    private static PortalInvoiceResponse toPortal(InvoiceResponse i) {
        InvoiceResponse.PaymentLine last = i.payments().isEmpty() ? null : i.payments().getLast();
        return new PortalInvoiceResponse(i.id(), i.engagementId(), i.invoiceNumber(), i.serviceCode(), i.taxYear(), i.status(),
            i.issuedOn(), i.dueOn(), i.overdue(),
            i.lines().stream().map(l -> new PortalInvoiceResponse.Line(l.description(), l.quantity(), l.amount())).toList(),
            i.total(), i.amountPaid(), i.balance(),
            last == null ? null : last.receivedOn(), last == null ? null : paidWith(last));
    }

    private static String paidWith(InvoiceResponse.PaymentLine p) {
        String ref = p.reference();
        return switch (p.method()) {
            case CARD -> ref == null ? "Card" : "Card ending " + ref;
            case CHECK -> ref == null ? "Check" : "Check " + ref;
            case ACH -> "Bank transfer";
            case CASH -> "Cash";
        };
    }

    /** Typing their own name is the client's signature. */
    private static void requireOwnName(Client me, String typed) {
        String name = me.getFirstName() + " " + me.getLastName();
        if (!normalise(typed).equals(normalise(name))) {
            throw new BusinessRuleException("Type your name exactly as it appears on your account: " + name);
        }
    }

    private static String normalise(String name) {
        return name == null ? "" : name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
