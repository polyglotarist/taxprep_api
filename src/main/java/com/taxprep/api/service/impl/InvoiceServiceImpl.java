package com.taxprep.api.service.impl;

import com.taxprep.api.enums.PaymentMethod;
import com.taxprep.api.enums.TestCard;
import com.taxprep.api.service.PaymentGateway;
import java.util.Optional;
import com.taxprep.api.dto.request.AddInvoiceLineRequest;
import com.taxprep.api.dto.request.CreateInvoiceRequest;
import com.taxprep.api.dto.request.RecordPaymentRequest;
import com.taxprep.api.dto.response.InvoiceResponse;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.Invoice;
import com.taxprep.api.entity.InvoiceLine;
import com.taxprep.api.entity.Payment;
import com.taxprep.api.enums.EngagementStatus;
import com.taxprep.api.enums.InvoiceStatus;
import com.taxprep.api.enums.LineType;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.mapper.InvoiceMapper;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.repository.InvoiceRepository;
import com.taxprep.api.service.InvoiceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InvoiceServiceImpl implements InvoiceService {

    /** Days the client has to pay after the invoice is issued. */
    static final int PAYMENT_TERMS_DAYS = 30;

    private final InvoiceRepository invoiceRepository;
    private final EngagementRepository engagementRepository;
    private final InvoiceMapper mapper;
    /** Empty when online payment is off (production, until a real provider is added). */
    private final Optional<PaymentGateway> paymentGateway;
    private final Clock clock;

    @Override
    @Transactional
    public InvoiceResponse create(CreateInvoiceRequest request) {
        Engagement engagement = engagementRepository.findById(request.engagementId())
            .orElseThrow(() -> new ResourceNotFoundException("Engagement", request.engagementId()));
        if (engagement.getStatus() == EngagementStatus.CANCELED) {
            throw new BusinessRuleException("Engagement " + engagement.getId() + " is canceled");
        }
        if (invoiceRepository.existsLiveForEngagement(engagement.getId())) {
            throw new BusinessRuleException("Engagement " + engagement.getId() + " already has an invoice");
        }
        Invoice saved = draft(engagement, request.notes());
        return toResponse(saved);
    }

    private Invoice draft(Engagement engagement, String notes) {
        Invoice invoice = new Invoice();
        invoice.setEngagement(engagement);
        invoice.setStatus(InvoiceStatus.DRAFT);
        invoice.setNotes(notes);
        invoice.setInvoiceNumber("INV-%d-%05d".formatted(today().getYear(), invoiceRepository.nextInvoiceSequence()));

        InvoiceLine fee = new InvoiceLine();
        fee.setLineType(LineType.SERVICE_FEE);
        fee.setDescription(engagement.getService().getName() + ", tax year " + engagement.getTaxYear());
        fee.setQuantity(1);
        fee.setUnitPrice(engagement.getQuotedFee());
        invoice.addLine(fee);

        Invoice saved = invoiceRepository.save(invoice);
        log.info("Invoice {} created for engagement {}", saved.getInvoiceNumber(), engagement.getId());
        return saved;
    }

    @Override
    public InvoiceResponse getById(Long id) {
        return toResponse(find(id));
    }

    @Override
    public Page<InvoiceResponse> search(InvoiceStatus status, Long clientId, Long engagementId, Pageable pageable) {
        LocalDate today = today();
        return invoiceRepository.search(status, clientId, engagementId, pageable)
            .map(invoice -> mapper.toResponse(invoice, today));
    }

    @Override
    @Transactional
    public InvoiceResponse addLine(Long invoiceId, AddInvoiceLineRequest request) {
        Invoice invoice = findDraft(invoiceId);
        InvoiceLine line = new InvoiceLine();
        line.setLineType(request.lineType());
        line.setDescription(request.description().trim());
        line.setQuantity(request.quantity());
        line.setUnitPrice(request.unitPrice());
        invoice.addLine(line);
        if (invoice.total().signum() < 0) {
            throw new BusinessRuleException("Discounts cannot exceed the invoice subtotal");
        }
        log.info("Invoice {} {} line added", invoice.getInvoiceNumber(), request.lineType());
        return toResponse(invoiceRepository.saveAndFlush(invoice));
    }

    @Override
    @Transactional
    public InvoiceResponse removeLine(Long invoiceId, Long lineId) {
        Invoice invoice = findDraft(invoiceId);
        InvoiceLine line = invoice.getLines().stream().filter(l -> l.getId().equals(lineId)).findFirst()
            .orElseThrow(() -> new ResourceNotFoundException("Invoice line", lineId));
        if (line.getLineType() == LineType.SERVICE_FEE) {
            throw new BusinessRuleException("The service fee line cannot be removed");
        }
        invoice.getLines().remove(line);
        if (invoice.total().signum() < 0) {
            throw new BusinessRuleException("Removing this line would make the total negative");
        }
        return toResponse(invoice);
    }

    @Override
    @Transactional
    public InvoiceResponse issue(Long invoiceId) {
        Invoice invoice = findDraft(invoiceId);
        if (invoice.total().signum() <= 0) {
            throw new BusinessRuleException("An invoice must total more than zero to be issued");
        }
        markIssued(invoice);
        return toResponse(invoice);
    }

    private void markIssued(Invoice invoice) {
        invoice.setStatus(InvoiceStatus.ISSUED);
        invoice.setIssuedOn(today());
        invoice.setDueOn(today().plusDays(PAYMENT_TERMS_DAYS));
        log.info("Invoice {} issued for {}", invoice.getInvoiceNumber(), invoice.total());
    }

    @Override
    @Transactional
    public void issueForFiledWork(Engagement engagement) {
        Optional<Invoice> existing = invoiceRepository.findFirstByEngagementIdAndStatusNot(engagement.getId(),
            InvoiceStatus.VOID);
        if (existing.isEmpty() && engagement.getQuotedFee().signum() <= 0) {
            return;   // free work gets no bill
        }
        Invoice invoice = existing.orElseGet(() -> draft(engagement, null));
        if (invoice.getStatus() == InvoiceStatus.DRAFT && invoice.total().signum() > 0) {
            markIssued(invoice);
        }
    }

    @Override
    @Transactional
    public InvoiceResponse payOnline(Long invoiceId, TestCard card, String loginEmail) {
        PaymentGateway gateway = paymentGateway
            .orElseThrow(() -> new BusinessRuleException("Online payment is not available; please pay at the office"));
        Invoice invoice = findForPayment(invoiceId);
        if (invoice.getStatus() != InvoiceStatus.ISSUED) {
            throw new BusinessRuleException("There is nothing to pay on invoice " + invoice.getInvoiceNumber());
        }
        String reference = gateway.charge(invoice.balance(), card);
        return addPayment(invoice, new RecordPaymentRequest(invoice.balance(), PaymentMethod.CARD, reference, null),
            loginEmail);
    }

    @Override
    @Transactional
    public InvoiceResponse recordPayment(Long invoiceId, RecordPaymentRequest request, String actor) {
        Invoice invoice = findForPayment(invoiceId);
        if (invoice.getStatus() != InvoiceStatus.ISSUED) {
            throw new BusinessRuleException("Payments can only be recorded on ISSUED invoices; this one is "
                + invoice.getStatus());
        }
        if (request.amount().compareTo(invoice.balance()) > 0) {
            throw new BusinessRuleException("Payment of " + request.amount() + " is more than the balance of "
                + invoice.balance());
        }
        return addPayment(invoice, request, actor);
    }

    private InvoiceResponse addPayment(Invoice invoice, RecordPaymentRequest request, String actor) {
        Payment payment = new Payment();
        payment.setAmount(request.amount());
        payment.setMethod(request.method());
        payment.setReference(request.reference());
        payment.setReceivedOn(request.receivedOn() != null ? request.receivedOn() : today());
        payment.setRecordedBy(actor);
        payment.setCreatedAt(clock.instant());
        invoice.addPayment(payment);
        if (invoice.balance().signum() == 0) {
            invoice.setStatus(InvoiceStatus.PAID);
        }
        log.info("Invoice {} payment {} by {}, balance {}", invoice.getInvoiceNumber(), request.amount(),
            request.method(), invoice.balance());
        return toResponse(invoiceRepository.saveAndFlush(invoice));
    }

    @Override
    @Transactional
    public InvoiceResponse voidInvoice(Long invoiceId) {
        Invoice invoice = find(invoiceId);
        if (invoice.getStatus() == InvoiceStatus.PAID || invoice.getStatus() == InvoiceStatus.VOID) {
            throw new BusinessRuleException("Invoice " + invoice.getInvoiceNumber() + " is " + invoice.getStatus());
        }
        if (!invoice.getPayments().isEmpty()) {
            throw new BusinessRuleException("Invoice " + invoice.getInvoiceNumber() + " has payments and cannot be voided");
        }
        invoice.setStatus(InvoiceStatus.VOID);
        log.info("Invoice {} voided", invoice.getInvoiceNumber());
        return toResponse(invoice);
    }

    private Invoice findDraft(Long id) {
        Invoice invoice = find(id);
        if (invoice.getStatus() != InvoiceStatus.DRAFT) {
            throw new BusinessRuleException("Invoice " + invoice.getInvoiceNumber() + " is " + invoice.getStatus()
                + "; only DRAFT invoices can be changed");
        }
        return invoice;
    }

    private Invoice findForPayment(Long id) {
        return invoiceRepository.findForPayment(id).orElseThrow(() -> new ResourceNotFoundException("Invoice", id));
    }

    private Invoice find(Long id) {
        return invoiceRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Invoice", id));
    }

    private InvoiceResponse toResponse(Invoice invoice) {
        return mapper.toResponse(invoice, today());
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
