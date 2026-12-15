package com.taxprep.api.unit;

import com.taxprep.api.dto.request.AddInvoiceLineRequest;
import com.taxprep.api.dto.request.CreateInvoiceRequest;
import com.taxprep.api.dto.request.RecordPaymentRequest;
import com.taxprep.api.dto.response.InvoiceResponse;
import com.taxprep.api.entity.Client;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.Invoice;
import com.taxprep.api.entity.InvoiceLine;
import com.taxprep.api.entity.TaxService;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.enums.EngagementStatus;
import com.taxprep.api.enums.InvoiceStatus;
import com.taxprep.api.enums.LineType;
import com.taxprep.api.enums.PaymentMethod;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.mapper.InvoiceMapper;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.repository.InvoiceRepository;
import com.taxprep.api.service.impl.InvoiceServiceImpl;
import com.taxprep.api.service.impl.TestPaymentGateway;
import com.taxprep.api.enums.TestCard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceImplTest {

    static final LocalDate TODAY = LocalDate.of(2026, 2, 10);

    @Mock InvoiceRepository invoiceRepository;
    @Mock EngagementRepository engagementRepository;

    InvoiceServiceImpl service;
    Engagement engagement;

    @BeforeEach
    void setUp() {
        service = new InvoiceServiceImpl(invoiceRepository, engagementRepository, new InvoiceMapper(),
            Optional.of(new TestPaymentGateway()), Clock.fixed(Instant.parse("2026-02-10T15:00:00Z"), ZoneOffset.UTC));

        Client maria = new Client();
        maria.setId(1L);
        maria.setClientType(ClientType.INDIVIDUAL);
        maria.setFirstName("Maria");
        maria.setLastName("Lopez");
        TaxService form1040 = new TaxService();
        form1040.setCode("1040");
        form1040.setName("Individual Return (Form 1040)");
        engagement = new Engagement();
        engagement.setId(10L);
        engagement.setClient(maria);
        engagement.setService(form1040);
        engagement.setTaxYear((short) 2025);
        engagement.setStatus(EngagementStatus.SIGNED);
        engagement.setQuotedFee(new BigDecimal("275.00"));
    }

    private Invoice invoice(InvoiceStatus status, String... extrasAndDiscounts) {
        Invoice invoice = new Invoice();
        invoice.setId(5L);
        invoice.setInvoiceNumber("INV-2026-00001");
        invoice.setEngagement(engagement);
        invoice.setStatus(status);
        invoice.addLine(line(1L, LineType.SERVICE_FEE, "275.00"));
        long id = 2;
        for (String spec : extrasAndDiscounts) {
            boolean discount = spec.startsWith("-");
            invoice.addLine(line(id++, discount ? LineType.DISCOUNT : LineType.EXTRA, spec.replace("-", "")));
        }
        if (status == InvoiceStatus.ISSUED) {
            invoice.setIssuedOn(TODAY.minusDays(5));
            invoice.setDueOn(TODAY.plusDays(25));
        }
        return invoice;
    }

    private static InvoiceLine line(Long id, LineType type, String price) {
        InvoiceLine line = new InvoiceLine();
        line.setId(id);
        line.setLineType(type);
        line.setDescription(type.name());
        line.setQuantity(1);
        line.setUnitPrice(new BigDecimal(price));
        return line;
    }

    private void stored(Invoice invoice) {
        lenient().when(invoiceRepository.findById(5L)).thenReturn(Optional.of(invoice));
        lenient().when(invoiceRepository.findForPayment(5L)).thenReturn(Optional.of(invoice));   // payments lock the row
    }

    private void saveReturnsArgument() {
        when(invoiceRepository.saveAndFlush(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void create_startsDraftWithServiceFeeLineAndNumber() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement));
        when(invoiceRepository.nextInvoiceSequence()).thenReturn(42L);
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceResponse response = service.create(new CreateInvoiceRequest(10L, null));

        assertThat(response.invoiceNumber()).isEqualTo("INV-2026-00042");
        assertThat(response.status()).isEqualTo(InvoiceStatus.DRAFT);
        assertThat(response.lines()).singleElement().satisfies(l -> {
            assertThat(l.lineType()).isEqualTo(LineType.SERVICE_FEE);
            assertThat(l.description()).isEqualTo("Individual Return (Form 1040), tax year 2025");
        });
        assertThat(response.total()).isEqualByComparingTo("275.00");
        assertThat(response.clientName()).isEqualTo("Maria Lopez");
    }

    @Test
    void create_whenInvoiceExists_throws409() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement));
        when(invoiceRepository.existsLiveForEngagement(10L)).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateInvoiceRequest(10L, null)))
            .isInstanceOf(BusinessRuleException.class);
        verify(invoiceRepository, never()).save(any());
    }

    @Test
    void create_forCanceledEngagement_throws409() {
        engagement.setStatus(EngagementStatus.CANCELED);
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement));

        assertThatThrownBy(() -> service.create(new CreateInvoiceRequest(10L, null)))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("canceled");
    }

    @Test
    void create_forUnknownEngagement_throws404() {
        when(engagementRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new CreateInvoiceRequest(99L, null)))
            .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void addLine_extraAndDiscount_updateTotals() {
        Invoice invoice = invoice(InvoiceStatus.DRAFT);
        stored(invoice);
        saveReturnsArgument();

        service.addLine(5L, new AddInvoiceLineRequest(LineType.EXTRA, " Schedule E ", 1, new BigDecimal("95.00")));
        InvoiceResponse response = service.addLine(5L,
            new AddInvoiceLineRequest(LineType.DISCOUNT, "Returning client", 1, new BigDecimal("30")));

        assertThat(response.subtotal()).isEqualByComparingTo("370.00");
        assertThat(response.discountTotal()).isEqualByComparingTo("30.00");
        assertThat(response.total()).isEqualByComparingTo("340.00");
        assertThat(response.total().scale()).isEqualTo(2);
        assertThat(response.lines()).extracting(InvoiceResponse.Line::description).contains("Schedule E");
    }

    @Test
    void addLine_discountLargerThanSubtotal_throws409() {
        stored(invoice(InvoiceStatus.DRAFT));

        assertThatThrownBy(() -> service.addLine(5L,
                new AddInvoiceLineRequest(LineType.DISCOUNT, "Too much", 1, new BigDecimal("300"))))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void addLine_onIssuedInvoice_throws409() {
        stored(invoice(InvoiceStatus.ISSUED));

        assertThatThrownBy(() -> service.addLine(5L,
                new AddInvoiceLineRequest(LineType.EXTRA, "Late", 1, BigDecimal.ONE)))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("only DRAFT");
    }

    @Test
    void removeLine_removesExtra() {
        stored(invoice(InvoiceStatus.DRAFT, "95.00"));

        assertThat(service.removeLine(5L, 2L).total()).isEqualByComparingTo("275.00");
    }

    @Test
    void removeLine_serviceFee_throws409() {
        stored(invoice(InvoiceStatus.DRAFT));

        assertThatThrownBy(() -> service.removeLine(5L, 1L))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("service fee");
    }

    @Test
    void removeLine_extraThatCoversADiscount_throws409() {
        stored(invoice(InvoiceStatus.DRAFT, "100.00", "-350.00"));

        assertThatThrownBy(() -> service.removeLine(5L, 2L)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void removeLine_unknown_throws404() {
        stored(invoice(InvoiceStatus.DRAFT));

        assertThatThrownBy(() -> service.removeLine(5L, 77L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void issue_setsDatesWith30DayTerms() {
        stored(invoice(InvoiceStatus.DRAFT));

        InvoiceResponse response = service.issue(5L);

        assertThat(response.status()).isEqualTo(InvoiceStatus.ISSUED);
        assertThat(response.issuedOn()).isEqualTo(TODAY);
        assertThat(response.dueOn()).isEqualTo(TODAY.plusDays(30));
        assertThat(response.overdue()).isFalse();
    }

    @Test
    void issue_zeroTotal_throws409() {
        stored(invoice(InvoiceStatus.DRAFT, "-275.00"));

        assertThatThrownBy(() -> service.issue(5L))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("more than zero");
    }

    @Test
    void recordPayment_partialThenFull_marksPaid() {
        Invoice invoice = invoice(InvoiceStatus.ISSUED);
        stored(invoice);
        saveReturnsArgument();

        InvoiceResponse partial = service.recordPayment(5L,
            new RecordPaymentRequest(new BigDecimal("200.00"), PaymentMethod.CARD, "4242", null), "fd");
        assertThat(partial.status()).isEqualTo(InvoiceStatus.ISSUED);
        assertThat(partial.balance()).isEqualByComparingTo("75.00");
        assertThat(partial.payments().getFirst().receivedOn()).isEqualTo(TODAY);
        assertThat(partial.payments().getFirst().recordedBy()).isEqualTo("fd");

        InvoiceResponse full = service.recordPayment(5L,
            new RecordPaymentRequest(new BigDecimal("75"), PaymentMethod.CHECK, "1043", TODAY.minusDays(1)), "fd");
        assertThat(full.status()).isEqualTo(InvoiceStatus.PAID);
        assertThat(full.balance()).isEqualByComparingTo("0");
    }

    @Test
    void recordPayment_moreThanBalance_throws409() {
        stored(invoice(InvoiceStatus.ISSUED));

        assertThatThrownBy(() -> service.recordPayment(5L,
                new RecordPaymentRequest(new BigDecimal("275.01"), PaymentMethod.CASH, null, null), "fd"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("more than the balance");
    }

    @Test
    void recordPayment_onDraft_throws409() {
        stored(invoice(InvoiceStatus.DRAFT));

        assertThatThrownBy(() -> service.recordPayment(5L,
                new RecordPaymentRequest(BigDecimal.TEN, PaymentMethod.CASH, null, null), "fd"))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void voidInvoice_unpaid_isVoided() {
        stored(invoice(InvoiceStatus.ISSUED));

        assertThat(service.voidInvoice(5L).status()).isEqualTo(InvoiceStatus.VOID);
    }

    @Test
    void voidInvoice_withPayments_throws409() {
        Invoice invoice = invoice(InvoiceStatus.ISSUED);
        stored(invoice);
        saveReturnsArgument();
        service.recordPayment(5L, new RecordPaymentRequest(BigDecimal.TEN, PaymentMethod.CASH, null, null), "fd");

        assertThatThrownBy(() -> service.voidInvoice(5L))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("has payments");
    }

    @Test
    void voidInvoice_alreadyPaid_throws409() {
        stored(invoice(InvoiceStatus.PAID));

        assertThatThrownBy(() -> service.voidInvoice(5L)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void getById_issuedPastDueDate_isOverdue() {
        Invoice invoice = invoice(InvoiceStatus.ISSUED);
        invoice.setDueOn(TODAY.minusDays(1));
        stored(invoice);

        assertThat(service.getById(5L).overdue()).isTrue();
    }

    @Test
    void getById_missing_throws404() {
        when(invoiceRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(99L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void search_mapsEveryInvoice() {
        Page<Invoice> page = new PageImpl<>(List.of(invoice(InvoiceStatus.DRAFT)));
        when(invoiceRepository.search(any(), any(), any(), any(Pageable.class))).thenReturn(page);

        assertThat(service.search(InvoiceStatus.DRAFT, 1L, null, PageRequest.of(0, 20)))
            .extracting(InvoiceResponse::invoiceNumber).containsExactly("INV-2026-00001");
    }

    @Test
    void payOnline_paysTheWholeBalance() {
        stored(invoice(InvoiceStatus.ISSUED));
        saveReturnsArgument();

        InvoiceResponse paid = service.payOnline(5L, TestCard.VISA_4242, "maria@example.com");

        assertThat(paid.status()).isEqualTo(InvoiceStatus.PAID);
        assertThat(paid.balance()).isEqualByComparingTo("0");
        assertThat(paid.payments()).singleElement().satisfies(p -> {
            assertThat(p.amount()).isEqualByComparingTo("275.00");
            assertThat(p.reference()).isEqualTo("4242");
            assertThat(p.recordedBy()).isEqualTo("maria@example.com");
        });
    }

    @Test
    void payOnline_declinedCard_recordsNothing() {
        Invoice invoice = invoice(InvoiceStatus.ISSUED);
        stored(invoice);

        assertThatThrownBy(() -> service.payOnline(5L, TestCard.VISA_0002, "maria@example.com"))
            .isInstanceOf(BusinessRuleException.class).hasMessageContaining("declined");
        assertThat(invoice.getPayments()).isEmpty();
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.ISSUED);
    }

    @Test
    void payOnline_twice_throws409() {
        stored(invoice(InvoiceStatus.PAID));

        assertThatThrownBy(() -> service.payOnline(5L, TestCard.VISA_4242, "maria@example.com"))
            .hasMessageContaining("nothing to pay");
    }

    @Test
    void payOnline_withoutAGateway_isNotAvailable() {
        InvoiceServiceImpl production = new InvoiceServiceImpl(invoiceRepository, engagementRepository,
            new InvoiceMapper(), Optional.empty(), Clock.systemUTC());

        assertThatThrownBy(() -> production.payOnline(5L, TestCard.VISA_4242, "maria@example.com"))
            .hasMessageContaining("not available");
    }

    @Test
    void filedWork_getsANewIssuedInvoice() {
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        service.issueForFiledWork(engagement);

        org.mockito.ArgumentCaptor<Invoice> saved = org.mockito.ArgumentCaptor.forClass(Invoice.class);
        verify(invoiceRepository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(InvoiceStatus.ISSUED);
        assertThat(saved.getValue().total()).isEqualByComparingTo("275.00");
        assertThat(saved.getValue().getDueOn()).isEqualTo(TODAY.plusDays(30));
    }

    @Test
    void filedWork_issuesTheDraftAndLeavesAPaidInvoiceAlone() {
        Invoice draft = invoice(InvoiceStatus.DRAFT, "95.00");
        when(invoiceRepository.findFirstByEngagementIdAndStatusNot(10L, InvoiceStatus.VOID)).thenReturn(Optional.of(draft));
        service.issueForFiledWork(engagement);
        assertThat(draft.getStatus()).isEqualTo(InvoiceStatus.ISSUED);

        Invoice paid = invoice(InvoiceStatus.PAID);
        when(invoiceRepository.findFirstByEngagementIdAndStatusNot(10L, InvoiceStatus.VOID)).thenReturn(Optional.of(paid));
        service.issueForFiledWork(engagement);
        assertThat(paid.getStatus()).isEqualTo(InvoiceStatus.PAID);
        verify(invoiceRepository, never()).save(any());
    }

    @Test
    void freeWork_getsNoInvoice() {
        engagement.setQuotedFee(BigDecimal.ZERO);

        service.issueForFiledWork(engagement);

        verify(invoiceRepository, never()).save(any());
    }
}
