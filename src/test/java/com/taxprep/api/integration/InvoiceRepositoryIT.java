package com.taxprep.api.integration;

import com.taxprep.api.TestcontainersConfiguration;
import com.taxprep.api.config.JpaAuditingConfig;
import com.taxprep.api.entity.Client;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.Invoice;
import com.taxprep.api.entity.InvoiceLine;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.enums.EngagementStatus;
import com.taxprep.api.enums.InvoiceStatus;
import com.taxprep.api.enums.LineType;
import com.taxprep.api.repository.ClientRepository;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.repository.InvoiceRepository;
import com.taxprep.api.repository.TaxServiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfiguration.class, JpaAuditingConfig.class})
class InvoiceRepositoryIT {

    @Autowired InvoiceRepository invoiceRepository;
    @Autowired EngagementRepository engagementRepository;
    @Autowired ClientRepository clientRepository;
    @Autowired TaxServiceRepository serviceRepository;

    Engagement engagement;

    @BeforeEach
    void seed() {
        Client maria = new Client();
        maria.setClientType(ClientType.INDIVIDUAL);
        maria.setFirstName("Maria");
        maria.setLastName("Lopez");
        maria.setEmail("maria@example.com");
        maria = clientRepository.save(maria);

        engagement = new Engagement();
        engagement.setClient(maria);
        engagement.setService(serviceRepository.findByCode("1040").orElseThrow());
        engagement.setTaxYear((short) 2025);
        engagement.setStatus(EngagementStatus.SIGNED);
        engagement.setQuotedFee(new BigDecimal("275.00"));
        engagement = engagementRepository.save(engagement);
    }

    private Invoice invoice(InvoiceStatus status) {
        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber("INV-TEST-" + invoiceRepository.nextInvoiceSequence());
        invoice.setEngagement(engagement);
        invoice.setStatus(status);
        InvoiceLine fee = new InvoiceLine();
        fee.setLineType(LineType.SERVICE_FEE);
        fee.setDescription("Form 1040");
        fee.setQuantity(1);
        fee.setUnitPrice(new BigDecimal("275.00"));
        invoice.addLine(fee);
        return invoice;
    }

    @Test
    void sequence_increases() {
        long first = invoiceRepository.nextInvoiceSequence();
        assertThat(invoiceRepository.nextInvoiceSequence()).isEqualTo(first + 1);
    }

    @Test
    void secondLiveInvoiceForAnEngagement_isRejectedButVoidDoesNotBlock() {
        invoiceRepository.saveAndFlush(invoice(InvoiceStatus.VOID));
        invoiceRepository.saveAndFlush(invoice(InvoiceStatus.DRAFT));

        assertThatThrownBy(() -> invoiceRepository.saveAndFlush(invoice(InvoiceStatus.ISSUED)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void existsLiveForEngagement_ignoresVoid() {
        invoiceRepository.saveAndFlush(invoice(InvoiceStatus.VOID));
        assertThat(invoiceRepository.existsLiveForEngagement(engagement.getId())).isFalse();
    }

    @Test
    void saveCascadesLines_andSearchFilters() {
        Invoice saved = invoiceRepository.saveAndFlush(invoice(InvoiceStatus.DRAFT));
        PageRequest page = PageRequest.of(0, 10);

        assertThat(invoiceRepository.findById(saved.getId()).orElseThrow().total()).isEqualByComparingTo("275.00");
        assertThat(invoiceRepository.search(null, null, null, page)).hasSize(1);
        assertThat(invoiceRepository.search(InvoiceStatus.DRAFT, engagement.getClient().getId(), engagement.getId(), page)).hasSize(1);
        assertThat(invoiceRepository.search(InvoiceStatus.PAID, null, null, page)).isEmpty();
    }
}
