package com.taxprep.api.unit;

import com.taxprep.api.dto.request.CreateEngagementRequest;
import com.taxprep.api.dto.request.QuoteEstimateRequest;
import com.taxprep.api.dto.request.RequestEstimateRequest;
import com.taxprep.api.dto.response.EngagementResponse;
import com.taxprep.api.dto.response.EstimateResponse;
import com.taxprep.api.dto.response.portal.PortalEstimateResponse;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.Client;
import com.taxprep.api.entity.EstimateRequest;
import com.taxprep.api.entity.ServiceCategory;
import com.taxprep.api.entity.TaxService;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.enums.EstimateStatus;
import com.taxprep.api.enums.Role;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.mapper.TaxServiceMapper;
import com.taxprep.api.repository.AppUserRepository;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.repository.EstimateRequestRepository;
import com.taxprep.api.repository.TaxServiceRepository;
import com.taxprep.api.service.EngagementService;
import com.taxprep.api.service.StaffService;
import com.taxprep.api.service.impl.EstimateServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EstimateServiceImplTest {

    static final LocalDate TODAY = LocalDate.of(2026, 2, 10);

    @Mock EstimateRequestRepository estimateRepository;
    @Mock TaxServiceRepository serviceRepository;
    @Mock EngagementRepository engagementRepository;
    @Mock AppUserRepository userRepository;
    @Mock EngagementService engagementService;
    @Mock StaffService staffService;

    EstimateServiceImpl service;
    Client nina;
    Client other;
    AppUser sam;

    @BeforeEach
    void setUp() {
        service = new EstimateServiceImpl(estimateRepository, serviceRepository, engagementRepository, userRepository,
            engagementService, staffService, Mappers.getMapper(TaxServiceMapper.class),
            Clock.fixed(Instant.parse("2026-02-10T15:00:00Z"), ZoneOffset.UTC));
        nina = client(1L);
        other = client(2L);
        sam = new AppUser();
        sam.setId(7L);
        sam.setRole(Role.PREPARER);
        sam.setFullName("Sam Rivera");
    }

    private static Client client(Long id) {
        Client c = new Client();
        c.setId(id);
        c.setClientType(ClientType.INDIVIDUAL);
        c.setFirstName("Nina");
        c.setLastName("Brooks");
        return c;
    }

    private static TaxService taxService(String code) {
        ServiceCategory category = new ServiceCategory();
        category.setCode("IND");
        TaxService s = new TaxService();
        s.setId(3L);
        s.setCode(code);
        s.setName("Individual Return");
        s.setBaseFee(new BigDecimal("275.00"));
        s.setCategory(category);
        return s;
    }

    private EstimateRequest stored(EstimateStatus status) {
        EstimateRequest e = new EstimateRequest();
        e.setId(5L);
        e.setClient(nina);
        e.setService(taxService("1040"));
        e.setTaxYear((short) 2025);
        e.setDetails("One W-2");
        e.setStatus(status);
        if (status == EstimateStatus.QUOTED) {
            e.setQuotedFee(new BigDecimal("370.00"));
            e.setValidUntil(TODAY.plusDays(30));
            e.setPreparer(sam);
        }
        when(estimateRepository.findById(5L)).thenReturn(Optional.of(e));
        return e;
    }

    @Test
    void request_isSavedAsNew() {
        when(serviceRepository.findById(3L)).thenReturn(Optional.of(taxService("1040")));
        when(estimateRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PortalEstimateResponse r = service.request(nina, new RequestEstimateRequest(3L, (short) 2025, "  "));

        assertThat(r.status()).isEqualTo(EstimateStatus.NEW);
        assertThat(r.details()).isNull();
        assertThat(r.startingFee()).isEqualByComparingTo("275.00");
        assertThat(r.quotedFee()).isNull();
    }

    @Test
    void request_refusesWhatMakesNoSense() {
        TaxService form = taxService("1040");
        when(serviceRepository.findById(3L)).thenReturn(Optional.of(form));

        assertThatThrownBy(() -> service.request(nina, new RequestEstimateRequest(3L, (short) 2027, null)))
            .hasMessageContaining("from 2020 to 2026");
        assertThatThrownBy(() -> service.request(nina, new RequestEstimateRequest(3L, (short) 2019, null)))
            .hasMessageContaining("from 2020 to 2026");

        when(engagementRepository.existsLive(1L, 3L, (short) 2025)).thenReturn(true);
        assertThatThrownBy(() -> service.request(nina, new RequestEstimateRequest(3L, (short) 2025, null)))
            .hasMessageContaining("already working on");

        when(estimateRepository.existsByClientIdAndServiceIdAndTaxYearAndStatusIn(eq(1L), eq(3L), eq((short) 2024), any()))
            .thenReturn(true);
        assertThatThrownBy(() -> service.request(nina, new RequestEstimateRequest(3L, (short) 2024, null)))
            .hasMessageContaining("already asked");

        form.setActive(false);
        assertThatThrownBy(() -> service.request(nina, new RequestEstimateRequest(3L, (short) 2025, null)))
            .hasMessageContaining("no longer offered");

        when(serviceRepository.findById(3L)).thenReturn(Optional.of(taxService("4868")));
        assertThatThrownBy(() -> service.request(nina, new RequestEstimateRequest(3L, (short) 2025, null)))
            .hasMessageContaining("extension belongs to a return");
        verify(estimateRepository, never()).save(any());
    }

    @Test
    void quote_setsPriceAndExpiry() {
        stored(EstimateStatus.NEW);
        when(userRepository.findById(7L)).thenReturn(Optional.of(sam));

        EstimateResponse r = service.quote(5L, new QuoteEstimateRequest(new BigDecimal("370.00"), 7L, "With a rental"), "fd");

        assertThat(r.status()).isEqualTo(EstimateStatus.QUOTED);
        assertThat(r.validUntil()).isEqualTo(TODAY.plusDays(30));
        assertThat(r.preparerName()).isEqualTo("Sam Rivera");
        assertThat(r.expired()).isFalse();
    }

    @Test
    void quote_withAFullPreparer_changesNothing() {
        EstimateRequest e = stored(EstimateStatus.NEW);
        when(userRepository.findById(7L)).thenReturn(Optional.of(sam));
        doThrow(new BusinessRuleException("at capacity")).when(staffService).checkCanTakeMore(sam, 1);

        assertThatThrownBy(() -> service.quote(5L, new QuoteEstimateRequest(BigDecimal.TEN, 7L, null), "fd"))
            .hasMessageContaining("capacity");
        assertThat(e.getStatus()).isEqualTo(EstimateStatus.NEW);
    }

    @Test
    void accept_opensTheEngagementAtTheQuotedPrice() {
        EstimateRequest e = stored(EstimateStatus.QUOTED);
        when(staffService.canTakeMore(sam, 1)).thenReturn(true);
        EngagementResponse opened = mock(EngagementResponse.class);
        when(opened.id()).thenReturn(40L);
        when(engagementService.openFromEstimate(any(), any(), any())).thenReturn(opened);

        service.accept(nina, 5L, "nina@example.com");

        ArgumentCaptor<CreateEngagementRequest> request = ArgumentCaptor.forClass(CreateEngagementRequest.class);
        verify(engagementService).openFromEstimate(request.capture(), eq(new BigDecimal("370.00")), eq("nina@example.com"));
        assertThat(request.getValue().preparerId()).isEqualTo(7L);
        assertThat(request.getValue().notes()).isEqualTo("One W-2");
        assertThat(e.getStatus()).isEqualTo(EstimateStatus.ACCEPTED);
        verify(engagementRepository).getReferenceById(40L);
    }

    @Test
    void accept_whenThePreparerFilledUp_opensUnassigned() {
        stored(EstimateStatus.QUOTED);
        when(staffService.canTakeMore(sam, 1)).thenReturn(false);
        when(engagementService.openFromEstimate(any(), any(), any())).thenReturn(mock(EngagementResponse.class));

        service.accept(nina, 5L, "nina@example.com");

        ArgumentCaptor<CreateEngagementRequest> request = ArgumentCaptor.forClass(CreateEngagementRequest.class);
        verify(engagementService).openFromEstimate(request.capture(), any(), any());
        assertThat(request.getValue().preparerId()).isNull();
    }

    @Test
    void accept_needsAPriceThatIsStillValid() {
        stored(EstimateStatus.NEW);
        assertThatThrownBy(() -> service.accept(nina, 5L, "n")).hasMessageContaining("no price to accept");

        stored(EstimateStatus.QUOTED).setValidUntil(TODAY.minusDays(1));
        assertThatThrownBy(() -> service.accept(nina, 5L, "n")).hasMessageContaining("expired");
        verify(engagementService, never()).openFromEstimate(any(), any(), any());
    }

    @Test
    void someoneElsesEstimate_isNotFound() {
        stored(EstimateStatus.QUOTED);

        assertThatThrownBy(() -> service.accept(other, 5L, "o")).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.decline(other, 5L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void decidedRequests_cannotChange() {
        stored(EstimateStatus.NEW);
        assertThat(service.decline(nina, 5L).status()).isEqualTo(EstimateStatus.DECLINED);
        assertThatThrownBy(() -> service.decline(nina, 5L)).hasMessageContaining("already DECLINED");
        assertThatThrownBy(() -> service.close(5L, "no", "fd")).hasMessageContaining("already DECLINED");
        assertThatThrownBy(() -> service.quote(5L, new QuoteEstimateRequest(BigDecimal.TEN, null, null), "fd"))
            .hasMessageContaining("already DECLINED");
    }

    @Test
    void close_tellsTheClientWhy() {
        stored(EstimateStatus.NEW);

        EstimateResponse r = service.close(5L, " We don't do this ", "fd");

        assertThat(r.status()).isEqualTo(EstimateStatus.CLOSED);
        assertThat(r.reply()).isEqualTo("We don't do this");
    }
}
