package com.taxprep.api.unit;

import com.taxprep.api.dto.request.CreateEngagementRequest;
import com.taxprep.api.dto.response.EngagementResponse;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.Client;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.EngagementStatusChange;
import com.taxprep.api.entity.ServiceCategory;
import com.taxprep.api.entity.TaxService;
import com.taxprep.api.enums.ClientType;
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
import com.taxprep.api.service.InvoiceService;
import com.taxprep.api.service.impl.EngagementServiceImpl;
import com.taxprep.api.service.impl.StaffServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyShort;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EngagementServiceImplTest {

    static final Instant NOW = Instant.parse("2026-02-10T15:00:00Z");

    @Mock EngagementRepository engagementRepository;
    @Mock EngagementStatusChangeRepository historyRepository;
    @Mock ClientRepository clientRepository;
    @Mock TaxServiceRepository serviceRepository;
    @Mock AppUserRepository userRepository;
    @Mock EngagementDocumentRepository documentRepository;
    @Mock DocumentService documentService;
    @Mock ReviewRoundRepository reviewRoundRepository;
    @Mock InvoiceService invoiceService;

    EngagementServiceImpl service;

    Client maria;
    TaxService form1040;
    AppUser preparer;

    @BeforeEach
    void setUp() {
        service = new EngagementServiceImpl(engagementRepository, historyRepository, clientRepository,
            serviceRepository, userRepository, documentRepository, documentService, new DueDateCalculator(),
            new StaffServiceImpl(userRepository, engagementRepository, null, Clock.fixed(NOW, ZoneOffset.UTC)),
            reviewRoundRepository, invoiceService, Mappers.getMapper(EngagementMapper.class),
            Clock.fixed(NOW, ZoneOffset.UTC));

        maria = new Client();
        maria.setId(1L);
        maria.setClientType(ClientType.INDIVIDUAL);
        maria.setFirstName("Maria");
        maria.setLastName("Lopez");

        ServiceCategory individual = new ServiceCategory();
        individual.setCode("IND");
        form1040 = new TaxService();
        form1040.setId(1L);
        form1040.setCode("1040");
        form1040.setBaseFee(new BigDecimal("275.00"));
        form1040.setActive(true);
        form1040.setCategory(individual);

        preparer = new AppUser();
        preparer.setId(2L);
        preparer.setEmail("preparer@taxprep.test");
        preparer.setRole(Role.PREPARER);
    }

    private void clientAndServiceExist() {
        when(clientRepository.findById(1L)).thenReturn(Optional.of(maria));
        when(serviceRepository.findById(1L)).thenReturn(Optional.of(form1040));
    }

    private Engagement engagement(EngagementStatus status) {
        Engagement e = new Engagement();
        e.setId(10L);
        e.setClient(maria);
        e.setService(form1040);
        e.setTaxYear((short) 2025);
        e.setStatus(status);
        e.setQuotedFee(form1040.getBaseFee());
        return e;
    }

    @Test
    void create_opensDraftWithQuotedFeeDueDateAndHistory() {
        clientAndServiceExist();
        when(userRepository.findById(2L)).thenReturn(Optional.of(preparer));
        when(engagementRepository.save(any(Engagement.class))).thenAnswer(inv -> {
            Engagement e = inv.getArgument(0);
            e.setId(10L);
            return e;
        });

        EngagementResponse response = service.create(
            new CreateEngagementRequest(1L, 1L, (short) 2025, 2L, null), "front_desk@taxprep.test");

        assertThat(response.status()).isEqualTo(EngagementStatus.DRAFT);
        assertThat(response.quotedFee()).isEqualByComparingTo("275.00");
        assertThat(response.dueDate()).isEqualTo(LocalDate.of(2026, 4, 15));
        assertThat(response.clientName()).isEqualTo("Maria Lopez");
        assertThat(response.preparerEmail()).isEqualTo("preparer@taxprep.test");

        ArgumentCaptor<EngagementStatusChange> change = ArgumentCaptor.forClass(EngagementStatusChange.class);
        verify(historyRepository).save(change.capture());
        assertThat(change.getValue().getToStatus()).isEqualTo(EngagementStatus.DRAFT);
        assertThat(change.getValue().getChangedBy()).isEqualTo("front_desk@taxprep.test");
        assertThat(change.getValue().getChangedAt()).isEqualTo(NOW);
    }

    @Test
    void create_whenDuplicate_throws409() {
        clientAndServiceExist();
        when(engagementRepository.existsLive(1L, 1L, (short) 2025)).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateEngagementRequest(1L, 1L, (short) 2025, null, null), "u"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("already has a 1040 engagement for 2025");
        verify(engagementRepository, never()).save(any());
    }

    @Test
    void create_forFutureYear_throws409() {
        clientAndServiceExist();

        assertThatThrownBy(() -> service.create(new CreateEngagementRequest(1L, 1L, (short) 2027, null, null), "u"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("has not started");
    }

    @Test
    void create_forAnonymisedClient_throws409() {
        maria.setAnonymised(true);
        clientAndServiceExist();

        assertThatThrownBy(() -> service.create(new CreateEngagementRequest(1L, 1L, (short) 2025, null, null), "u"))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void create_forInactiveService_throws409() {
        form1040.setActive(false);
        clientAndServiceExist();

        assertThatThrownBy(() -> service.create(new CreateEngagementRequest(1L, 1L, (short) 2025, null, null), "u"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("no longer offered");
    }

    @Test
    void create_withUnknownClient_throws404() {
        when(clientRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new CreateEngagementRequest(9L, 1L, (short) 2025, null, null), "u"))
            .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void changeStatus_allowedMove_updatesAndRecordsHistory() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.LETTER_SENT)));

        EngagementResponse response = service.changeStatus(10L, EngagementStatus.SIGNED, "Signed in office", "fd");

        assertThat(response.status()).isEqualTo(EngagementStatus.SIGNED);
        assertThat(response.signedAt()).isEqualTo(NOW);
        assertThat(response.allowedNextStatuses()).containsExactlyInAnyOrder(
            EngagementStatus.AWAITING_DOCS, EngagementStatus.CANCELED);
        verify(historyRepository).save(any(EngagementStatusChange.class));
    }

    @Test
    void changeStatus_toFiled_setsFiledAtAndSendsTheBill() {
        Engagement signed = engagement(EngagementStatus.READY_TO_FILE);
        signed.setReturnSignedAt(NOW);
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(signed));

        assertThat(service.changeStatus(10L, EngagementStatus.FILED, null, "p").filedAt()).isEqualTo(NOW);
        verify(invoiceService).issueForFiledWork(signed);
    }

    @Test
    void filingBeforeTheClientSigned_throws409() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.READY_TO_FILE)));

        assertThatThrownBy(() -> service.changeStatus(10L, EngagementStatus.FILED, null, "p"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("client has to sign");
        verify(invoiceService, never()).issueForFiledWork(any());
    }

    @Test
    void signReturn_onlyOnceAndOnlyWhenReadyToFile() {
        Engagement ready = engagement(EngagementStatus.READY_TO_FILE);
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(ready));

        EngagementResponse r = service.signReturn(10L, "Return signed electronically by Maria Lopez", "maria@example.com");

        assertThat(r.returnSignedAt()).isEqualTo(NOW);
        assertThat(r.returnSignedBy()).isEqualTo("maria@example.com");
        assertThatThrownBy(() -> service.signReturn(10L, "again", "m")).hasMessageContaining("already signed");

        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.IN_REVIEW)));
        assertThatThrownBy(() -> service.signReturn(10L, "early", "m")).hasMessageContaining("no finished return");
    }

    @Test
    void goingBackToPreparation_dropsTheSignature() {
        Engagement signed = engagement(EngagementStatus.READY_TO_FILE);
        signed.setPreparer(preparer);
        signed.setReturnSignedAt(NOW);
        signed.setReturnSignedBy("maria@example.com");
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(signed));

        EngagementResponse r = service.changeStatus(10L, EngagementStatus.IN_PREP, "Client found a missing 1099", "p");

        assertThat(r.returnSignedAt()).isNull();
        assertThat(r.returnSignedBy()).isNull();
    }

    @Test
    void setResult_onlyInPreparationAndOnlyForReturns() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.IN_PREP)));
        assertThat(service.setResult(10L, new BigDecimal("-120.50")).resultAmount()).isEqualByComparingTo("-120.50");

        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.READY_TO_FILE)));
        assertThatThrownBy(() -> service.setResult(10L, BigDecimal.TEN)).hasMessageContaining("in preparation");

        Engagement extension = engagement(EngagementStatus.IN_PREP);
        extension.setService(service("4868", "IND", 5));
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(extension));
        assertThatThrownBy(() -> service.setResult(10L, BigDecimal.TEN)).hasMessageContaining("no refund or tax owed");
    }

    @Test
    void reviewWithoutAResult_throws409() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.IN_PREP)));

        assertThatThrownBy(() -> service.changeStatus(10L, EngagementStatus.IN_REVIEW, null, "p"))
            .hasMessageContaining("Enter the result");
    }

    @Test
    void openFromEstimate_usesTheAgreedFeeAndSendsTheLetter() {
        clientAndServiceExist();
        when(engagementRepository.save(any(Engagement.class))).thenAnswer(inv -> {
            Engagement e = inv.getArgument(0);
            e.setId(10L);
            return e;
        });

        EngagementResponse r = service.openFromEstimate(new CreateEngagementRequest(1L, 1L, (short) 2025, null, null),
            new BigDecimal("370.00"), "maria@example.com");

        assertThat(r.quotedFee()).isEqualByComparingTo("370.00");
        assertThat(r.status()).isEqualTo(EngagementStatus.LETTER_SENT);
        verify(documentService).createChecklist(any());
    }

    @Test
    void changeStatus_illegalMove_throws409AndRecordsNothing() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.DRAFT)));

        assertThatThrownBy(() -> service.changeStatus(10L, EngagementStatus.FILED, null, "p"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("cannot move from DRAFT to FILED");
        verify(historyRepository, never()).save(any());
    }

    @Test
    void changeStatus_toInPrepWithoutPreparer_throws409() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.AWAITING_DOCS)));

        assertThatThrownBy(() -> service.changeStatus(10L, EngagementStatus.IN_PREP, null, "p"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("Assign a preparer");
    }

    @Test
    void assignPreparer_rejectsUsersWhoAreNotPreparers() {
        AppUser reviewer = new AppUser();
        reviewer.setId(3L);
        reviewer.setRole(Role.REVIEWER);
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.DRAFT)));
        when(userRepository.findById(3L)).thenReturn(Optional.of(reviewer));

        assertThatThrownBy(() -> service.assignPreparer(10L, 3L))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("not an active preparer");
    }

    @Test
    void assignPreparer_rejectsDisabledPreparer() {
        preparer.setEnabled(false);
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.DRAFT)));
        when(userRepository.findById(2L)).thenReturn(Optional.of(preparer));

        assertThatThrownBy(() -> service.assignPreparer(10L, 2L)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void assignPreparer_onFiledEngagement_throws409() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.FILED)));

        assertThatThrownBy(() -> service.assignPreparer(10L, 2L)).isInstanceOf(BusinessRuleException.class);
        verify(userRepository, never()).findById(anyLong());
    }

    @Test
    void assignPreparer_setsPreparer() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.SIGNED)));
        when(userRepository.findById(2L)).thenReturn(Optional.of(preparer));

        assertThat(service.assignPreparer(10L, 2L).preparerId()).isEqualTo(2L);
    }

    @Test
    void setExtension_movesDueDateToOctober() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.IN_PREP)));

        EngagementResponse response = service.setExtension(10L, true);

        assertThat(response.extensionFiled()).isTrue();
        assertThat(response.dueDate()).isEqualTo(LocalDate.of(2026, 10, 15));
    }

    @Test
    void setExtension_onAdvisoryService_throws409() {
        form1040.getCategory().setCode("ADV");
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.IN_PREP)));

        assertThatThrownBy(() -> service.setExtension(10L, true))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("no filing deadline");
    }

    @Test
    void setExtension_afterFiling_throws409() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.ACCEPTED)));

        assertThatThrownBy(() -> service.setExtension(10L, true)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void history_returnsChangesInOrder() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.LETTER_SENT)));
        EngagementStatusChange opened = new EngagementStatusChange();
        opened.setToStatus(EngagementStatus.DRAFT);
        EngagementStatusChange sent = new EngagementStatusChange();
        sent.setFromStatus(EngagementStatus.DRAFT);
        sent.setToStatus(EngagementStatus.LETTER_SENT);
        when(historyRepository.findByEngagementIdOrderByChangedAtAscIdAsc(10L)).thenReturn(List.of(opened, sent));

        assertThat(service.history(10L)).extracting(h -> h.toStatus())
            .containsExactly(EngagementStatus.DRAFT, EngagementStatus.LETTER_SENT);
    }

    @Test
    void getById_whenMissing_throws404() {
        when(engagementRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(99L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void search_passesFiltersThrough() {
        when(engagementRepository.search(any(), any(), any(), anyShort(), any(Pageable.class))).thenReturn(Page.empty());

        service.search(EngagementStatus.IN_PREP, 1L, 2L, (short) 2025, PageRequest.of(0, 20));

        verify(engagementRepository).search(EngagementStatus.IN_PREP, 1L, 2L, (short) 2025, PageRequest.of(0, 20));
    }

    @Test
    void create_buildsTheDocumentChecklist() {
        clientAndServiceExist();
        when(engagementRepository.save(any(Engagement.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(new CreateEngagementRequest(1L, 1L, (short) 2025, null, null), "fd");

        verify(documentService).createChecklist(any(Engagement.class));
    }

    @Test
    void changeStatus_toInPrepWithOpenRequiredDocuments_throws409() {
        Engagement e = engagement(EngagementStatus.AWAITING_DOCS);
        e.setPreparer(preparer);
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(e));
        when(documentRepository.countOpenRequired(eq(10L), any())).thenReturn(2L);

        assertThatThrownBy(() -> service.changeStatus(10L, EngagementStatus.IN_PREP, null, "p"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("2 required document(s)");
    }

    @Test
    void changeStatus_toInPrepWithChecklistDone_succeeds() {
        Engagement e = engagement(EngagementStatus.AWAITING_DOCS);
        e.setPreparer(preparer);
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(e));
        when(documentRepository.countOpenRequired(eq(10L), any())).thenReturn(0L);

        assertThat(service.changeStatus(10L, EngagementStatus.IN_PREP, null, "p").status())
            .isEqualTo(EngagementStatus.IN_PREP);
    }

    @Test
    void changeStatus_rejectedBackToInPrep_skipsTheDocumentCheck() {
        Engagement e = engagement(EngagementStatus.REJECTED);
        e.setPreparer(preparer);
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(e));

        service.changeStatus(10L, EngagementStatus.IN_PREP, "IRS rejected: dependent SSN typo", "p");

        verify(documentRepository, never()).countOpenRequired(anyLong(), any());
    }

    @Test
    void submittingForReview_opensTheNextRound() {
        Engagement e = engagement(EngagementStatus.IN_PREP);
        e.setPreparer(preparer);
        e.setResultAmount(new BigDecimal("1840.00"));
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(e));
        when(reviewRoundRepository.countByEngagementId(10L)).thenReturn(1);

        service.changeStatus(10L, EngagementStatus.IN_REVIEW, null, "preparer@taxprep.test");

        ArgumentCaptor<com.taxprep.api.entity.ReviewRound> round = ArgumentCaptor.forClass(com.taxprep.api.entity.ReviewRound.class);
        verify(reviewRoundRepository).save(round.capture());
        assertThat(round.getValue().getRound()).isEqualTo(2);
        assertThat(round.getValue().getSubmittedBy()).isEqualTo("preparer@taxprep.test");
        assertThat(round.getValue().getSubmittedAt()).isEqualTo(NOW);
    }

    @Test
    void genericMoveOutOfReview_isRefused() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.IN_REVIEW)));

        assertThatThrownBy(() -> service.changeStatus(10L, EngagementStatus.READY_TO_FILE, null, "p"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("approves it or sends it back");
    }

    @Test
    void cancelingInReview_dropsTheOpenRound() {
        com.taxprep.api.entity.ReviewRound open = new com.taxprep.api.entity.ReviewRound();
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.IN_REVIEW)));
        when(reviewRoundRepository.findByEngagementIdAndDecisionIsNull(10L)).thenReturn(Optional.of(open));

        service.changeStatus(10L, EngagementStatus.CANCELED, "Client moved away", "admin");

        verify(reviewRoundRepository).delete(open);
    }

    @Test
    void completeReview_onlyFromReview() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.IN_PREP)));

        assertThatThrownBy(() -> service.completeReview(10L, EngagementStatus.READY_TO_FILE, null, "r"))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void completeReview_approves() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement(EngagementStatus.IN_REVIEW)));

        assertThat(service.completeReview(10L, EngagementStatus.READY_TO_FILE, "ok", "r").status())
            .isEqualTo(EngagementStatus.READY_TO_FILE);
    }

    // ---- Extensions (Form 4868 / 7004) ----

    private TaxService service(String code, String category, long id) {
        com.taxprep.api.entity.ServiceCategory c = new com.taxprep.api.entity.ServiceCategory();
        c.setCode(category);
        TaxService s = new TaxService();
        s.setId(id);
        s.setCode(code);
        s.setName("Form " + code);
        s.setBaseFee(new BigDecimal("75.00"));
        s.setActive(true);
        s.setCategory(c);
        return s;
    }

    @Test
    void extension_linksToTheReturnAndIsDueOnItsOriginalDeadline() {
        Engagement ret = engagement(EngagementStatus.AWAITING_DOCS);   // 1040, 2025, client Maria
        when(clientRepository.findById(1L)).thenReturn(Optional.of(maria));
        when(serviceRepository.findById(5L)).thenReturn(Optional.of(service("4868", "IND", 5)));
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(ret));
        when(engagementRepository.save(any(Engagement.class))).thenAnswer(inv -> inv.getArgument(0));

        EngagementResponse ext = service.create(new CreateEngagementRequest(1L, 5L, (short) 2025, null, null, 10L), "fd");

        assertThat(ext.extendsEngagementId()).isEqualTo(10L);
        assertThat(ext.extendsLabel()).isEqualTo("1040 · 2025");
        assertThat(ext.dueDate()).isEqualTo(LocalDate.of(2026, 4, 15));
    }

    @Test
    void extension_withoutAReturn_throws409() {
        when(clientRepository.findById(1L)).thenReturn(Optional.of(maria));
        when(serviceRepository.findById(5L)).thenReturn(Optional.of(service("4868", "IND", 5)));

        assertThatThrownBy(() -> service.create(new CreateEngagementRequest(1L, 5L, (short) 2025, null, null), "fd"))
            .hasMessageContaining("Pick the return");
    }

    @Test
    void extension_wrongFormForTheReturn_throws409() {
        Engagement ret = engagement(EngagementStatus.AWAITING_DOCS);   // a 1040
        when(clientRepository.findById(1L)).thenReturn(Optional.of(maria));
        when(serviceRepository.findById(6L)).thenReturn(Optional.of(service("7004", "BUS", 6)));
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(ret));

        assertThatThrownBy(() -> service.create(new CreateEngagementRequest(1L, 6L, (short) 2025, null, null, 10L), "fd"))
            .hasMessageContaining("Form 7004 can't extend a 1040");
    }

    @Test
    void extension_afterTheOriginalDeadline_throws409() {
        Engagement ret = engagement(EngagementStatus.IN_PREP);
        ret.setTaxYear((short) 2024);                                    // due April 15, 2025; "today" is Feb 10, 2026
        when(clientRepository.findById(1L)).thenReturn(Optional.of(maria));
        when(serviceRepository.findById(5L)).thenReturn(Optional.of(service("4868", "IND", 5)));
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(ret));

        assertThatThrownBy(() -> service.create(new CreateEngagementRequest(1L, 5L, (short) 2024, null, null, 10L), "fd"))
            .hasMessageContaining("Too late for an extension")
            .hasMessageContaining("April 15, 2025");
    }

    @Test
    void extension_whenTheReturnAlreadyHasOne_throws409() {
        Engagement ret = engagement(EngagementStatus.IN_PREP);
        when(clientRepository.findById(1L)).thenReturn(Optional.of(maria));
        when(serviceRepository.findById(5L)).thenReturn(Optional.of(service("4868", "IND", 5)));
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(ret));
        when(engagementRepository.findFirstByExtendsEngagementIdAndStatusNot(10L, EngagementStatus.CANCELED))
            .thenReturn(Optional.of(new Engagement()));

        assertThatThrownBy(() -> service.create(new CreateEngagementRequest(1L, 5L, (short) 2025, null, null, 10L), "fd"))
            .hasMessageContaining("already has an extension");
    }

    @Test
    void ordinaryService_cannotExtendAnything() {
        clientAndServiceExist();

        assertThatThrownBy(() -> service.create(new CreateEngagementRequest(1L, 1L, (short) 2025, null, null, 10L), "fd"))
            .hasMessageContaining("Only extension services");
    }

    @Test
    void filingTheExtension_extendsTheReturn_andRejectionUndoesIt() {
        Engagement ret = engagement(EngagementStatus.IN_PREP);
        ret.setId(10L);
        ret.setDueDate(LocalDate.of(2026, 4, 15));
        Engagement ext = engagement(EngagementStatus.READY_TO_FILE);
        ext.setId(11L);
        ext.setService(service("4868", "IND", 5));
        ext.setExtendsEngagement(ret);
        when(engagementRepository.findById(11L)).thenReturn(Optional.of(ext));

        service.changeStatus(11L, EngagementStatus.FILED, null, "preparer@taxprep.test");

        assertThat(ret.isExtensionFiled()).isTrue();
        assertThat(ret.getDueDate()).isEqualTo(LocalDate.of(2026, 10, 15));
        ArgumentCaptor<EngagementStatusChange> notes = ArgumentCaptor.forClass(EngagementStatusChange.class);
        verify(historyRepository, org.mockito.Mockito.atLeast(2)).save(notes.capture());
        assertThat(notes.getAllValues()).anySatisfy(n -> {
            assertThat(n.getEngagementId()).isEqualTo(10L);
            assertThat(n.getNote()).contains("Extension filed (4868, engagement 11); due 2026-10-15");
        });

        service.changeStatus(11L, EngagementStatus.REJECTED, null, "preparer@taxprep.test");

        assertThat(ret.isExtensionFiled()).isFalse();
        assertThat(ret.getDueDate()).isEqualTo(LocalDate.of(2026, 4, 15));
    }

    @Test
    void manualExtensionSwitch_afterTheOriginalDeadline_throws409() {
        Engagement late = engagement(EngagementStatus.IN_PREP);
        late.setTaxYear((short) 2024);
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(late));

        assertThatThrownBy(() -> service.setExtension(10L, true)).hasMessageContaining("Too late");
        assertThat(service.setExtension(10L, false).extensionFiled()).isFalse();   // turning it off is always allowed
    }

    @Test
    void getById_showsTheLinkedExtension() {
        Engagement ret = engagement(EngagementStatus.IN_PREP);
        Engagement ext = engagement(EngagementStatus.FILED);
        ext.setId(11L);
        ext.setService(service("4868", "IND", 5));
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(ret));
        when(engagementRepository.findFirstByExtendsEngagementIdAndStatusNot(10L, EngagementStatus.CANCELED)).thenReturn(Optional.of(ext));

        EngagementResponse r = service.getById(10L);

        assertThat(r.extensionEngagementId()).isEqualTo(11L);
        assertThat(r.extensionLabel()).isEqualTo("4868 · FILED");
        assertThat(r.originalDueDate()).isEqualTo(LocalDate.of(2026, 4, 15));
    }
}
