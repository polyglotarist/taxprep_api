package com.taxprep.api.config;

import com.taxprep.api.dto.request.QuoteEstimateRequest;
import com.taxprep.api.dto.request.RequestEstimateRequest;
import com.taxprep.api.service.EstimateService;
import org.springframework.data.domain.Pageable;
import java.util.Map;
import com.taxprep.api.dto.request.AddInvoiceLineRequest;
import com.taxprep.api.dto.request.ClientRequest;
import com.taxprep.api.dto.request.CreateEngagementRequest;
import com.taxprep.api.dto.request.CreateInvoiceRequest;
import com.taxprep.api.dto.request.RecordPaymentRequest;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.EngagementDocument;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.enums.DocumentStatus;
import com.taxprep.api.enums.EngagementStatus;
import com.taxprep.api.enums.FilingStatus;
import com.taxprep.api.enums.LineType;
import com.taxprep.api.enums.PaymentMethod;
import com.taxprep.api.enums.Role;
import com.taxprep.api.repository.AppUserRepository;
import com.taxprep.api.repository.ClientRepository;
import com.taxprep.api.repository.EngagementDocumentRepository;
import com.taxprep.api.repository.TaxServiceRepository;
import com.taxprep.api.service.ClientService;
import com.taxprep.api.service.EngagementService;
import com.taxprep.api.service.InvoiceService;
import com.taxprep.api.service.ReviewService;
import com.taxprep.api.service.MessageService;
import com.taxprep.api.service.AppointmentService;
import com.taxprep.api.service.FirmHours;
import com.taxprep.api.service.DueDateCalculator;
import com.taxprep.api.dto.request.BookAppointmentRequest;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;

/**
 * Made-up clients, engagements in every stage, documents and invoices, so the app has something to show.
 * Local and demo profiles, runs once (skipped when any client exists), off in tests (app.demo-data=false).
 */
@Slf4j
@Component
@Profile({"local", "demo"})
@Order(2)
@ConditionalOnProperty(name = "app.demo-data", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class DemoDataSeeder implements CommandLineRunner {

    private static final String SEED = "demo-seed";
    /** What each made-up return says: refund, or tax owed when negative. */
    private static final Map<String, String> RESULTS = Map.of("1040", "1840.00", "1040-X", "1215.00", "STATE", "0.00",
        "1065", "0.00", "1120-S", "0.00");
    private static final byte[] SAMPLE_PDF = """
        %PDF-1.4
        % TaxPrep demo document. Not a real tax form.
        """.getBytes(StandardCharsets.US_ASCII);

    private final ClientRepository clientRepository;
    private final AppUserRepository userRepository;
    private final TaxServiceRepository serviceRepository;
    private final EngagementDocumentRepository documentRepository;
    private final ClientService clientService;
    private final EngagementService engagementService;
    private final InvoiceService invoiceService;
    private final EstimateService estimateService;
    private final ReviewService reviewService;
    private final MessageService messageService;
    private final AppointmentService appointmentService;
    private final FirmHours firmHours;
    private final EngagementRepository engagementRepository;
    private final DueDateCalculator dueDates;
    private final FileStorage storage;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Override
    @Transactional
    public void run(String... args) throws IOException {
        if (clientRepository.count() > 0) {
            return;
        }
        long sam = userRepository.findByEmail("preparer@taxprep.test").orElseThrow().getId();
        long jordan = secondPreparer();

        long maria = individual("Maria", "Lopez", "maria.lopez@example.com", FilingStatus.MARRIED_FILING_JOINTLY, "4321", "Naples");
        long james = individual("James", "Carter", "james.carter@example.com", FilingStatus.SINGLE, "1188", "Fort Myers");
        long aisha = individual("Aisha", "Thompson", "aisha.thompson@example.com", FilingStatus.HEAD_OF_HOUSEHOLD, "7702", "Tampa");
        long daniel = individual("Daniel", "Kim", "daniel.kim@example.com", FilingStatus.SINGLE, "3390", "Sarasota");
        long hughes = individual("Robert", "Hughes", "robert.hughes@example.com", FilingStatus.MARRIED_FILING_JOINTLY, "2045", "Naples");
        long patel = business("Dev", "Patel", "Patel Dental PLLC", "office@pateldental.example", "9876");
        long gulf = business("Rosa", "Alvarez", "Gulf Coast Landscaping LLC", "rosa@gulfcoastlandscaping.example", "5521");
        long bakery = business("Tom", "Nguyen", "Bayview Bakery Inc", "tom@bayviewbakery.example", "6610");

        int thisYear = clock.instant().atZone(clock.getZone()).getYear();
        short current = (short) thisYear;
        short last = (short) (thisYear - 1);

        // Work in progress for the coming filing season
        engagement(james, "1040", current, null, EngagementStatus.DRAFT, false);
        engagement(aisha, "1040-SC", current, jordan, EngagementStatus.LETTER_SENT, false);
        engagement(patel, "1120", current, jordan, EngagementStatus.SIGNED, false);
        long mariaReturn = engagement(maria, "1040", current, sam, EngagementStatus.AWAITING_DOCS, false);
        partlyCollected(mariaReturn);
        long danielReturn = engagement(daniel, "1040", current, sam, EngagementStatus.IN_PREP, false);
        long gulfReturn = engagement(gulf, "1065", current, sam, EngagementStatus.IN_REVIEW, false);
        engagement(hughes, "AUDIT", last, jordan, EngagementStatus.AWAITING_DOCS, false);
        engagement(maria, "PLAN", current, sam, EngagementStatus.LETTER_SENT, false);

        // The start of the journey: a new client waiting for a price, and one who has a price to answer
        long nina = individual("Nina", "Brooks", "nina.brooks@example.com", FilingStatus.SINGLE, "8214", "Bonita Springs");
        estimateService.request(clientRepository.findById(nina).orElseThrow(), new RequestEstimateRequest(
            serviceRepository.findByCode("1040").orElseThrow().getId(), last,
            "W-2 job, Rental property\n\nI rented out my condo for the first time and have not filed for last year yet."));
        var bookkeeping = estimateService.request(clientRepository.findById(maria).orElseThrow(), new RequestEstimateRequest(
            serviceRepository.findByCode("BOOK").orElseThrow().getId(), current, "My husband is starting a small catering business."));
        estimateService.quote(bookkeeping.id(), new QuoteEstimateRequest(new BigDecimal("280.00"), sam,
            "Returning-client price, per month. Includes a quarterly check-in with Sam."), "front_desk@taxprep.test");

        // The end of the journey: reviewed, and waiting for Maria to look at the result and sign
        long mariaAmended = engagement(maria, "1040-X", last, sam, EngagementStatus.READY_TO_FILE, false);
        messageService.staffSend(mariaAmended, "Good news, Maria: with the late 1099 and the education credit your "
            + "amended return comes out in your favor. Please check the result and sign so we can file it.", "preparer@taxprep.test");

        // Last season, finished
        long bakeryReturn = engagement(bakery, "1120-S", last, jordan, EngagementStatus.FILED, true);
        long hughesReturn = engagement(hughes, "1040", last, sam, EngagementStatus.ACCEPTED, false);
        long mariaState = engagement(maria, "STATE", last, sam, EngagementStatus.ACCEPTED, false);

        // Invoices: draft with an extra, issued unpaid, partly paid, paid
        long danielInvoice = invoiceService.create(new CreateInvoiceRequest(danielReturn, null)).id();
        invoiceService.addLine(danielInvoice, new AddInvoiceLineRequest(LineType.EXTRA, "Schedule E – rental property", 1, new BigDecimal("95.00")));
        invoiceService.addLine(gulfInvoice(gulfReturn), new AddInvoiceLineRequest(LineType.EXTRA, "Schedule K-1, per partner", 3, new BigDecimal("40.00")));
        issued(bakeryReturn, null);
        issued(mariaState, new BigDecimal("50.00"));
        long hughesInvoice = issued(hughesReturn, null);
        invoiceService.addLine(invoiceService.create(new CreateInvoiceRequest(mariaReturn, "Returning client")).id(),
            new AddInvoiceLineRequest(LineType.DISCOUNT, "Returning client discount", 1, new BigDecimal("25.00")));
        invoiceService.recordPayment(hughesInvoice, new RecordPaymentRequest(new BigDecimal("275.00"), PaymentMethod.CARD, "4242", null), SEED);

        // Conversations: Maria's question is waiting for the firm; Dental office asked about extensions
        messageService.staffSend(mariaReturn, "Hi Maria, thanks for the W-2. We still need a copy of your photo ID "
            + "(front and back) before we can start.", "preparer@taxprep.test");
        messageService.clientSend(mariaReturn, "Thanks Sam! I'll upload it tonight. Do you also need the 1098 from "
            + "our new mortgage?", "client@taxprep.test", "Maria Lopez");
        long patelReturn = engagementRepository.search(null, patel, null, null, Pageable.unpaged())
            .getContent().getFirst().getId();
        messageService.clientSend(patelReturn, "Our books for December won't be closed until mid-February. "
            + "Should we file an extension?", "office@pateldental.example", "Patel Dental PLLC");

        // Appointments: Maria with Sam on the next business morning, Patel Dental with Jordan two business days later
        java.time.LocalDate day = nextBusinessDay(java.time.LocalDate.now(clock.withZone(firmHours.zone())));
        appointmentService.book(new BookAppointmentRequest(maria, sam, mariaReturn,
            day.atTime(10, 0).atZone(firmHours.zone()).toInstant(), 30, "Go over the documents still needed"), SEED);
        appointmentService.book(new BookAppointmentRequest(patel, jordan, patelReturn,
            nextBusinessDay(nextBusinessDay(day)).atTime(14, 0).atZone(firmHours.zone()).toInstant(), 60,
            "Year-end close and extension"), SEED);

        // Maria Lopez can sign in to the portal as client@taxprep.test (created by DevDataSeeder)
        userRepository.findByEmail("client@taxprep.test")
            .ifPresent(login -> clientRepository.findById(maria).orElseThrow().setPortalUser(login));

        log.info("Demo data seeded: {} clients", clientRepository.count());
    }

    private long gulfInvoice(long engagementId) {
        return invoiceService.create(new CreateInvoiceRequest(engagementId, null)).id();
    }

    private long issued(long engagementId, BigDecimal paid) {
        // Filing the return already issued its invoice
        long id = invoiceService.search(null, null, engagementId, Pageable.unpaged()).getContent().getFirst().id();
        if (paid != null) {
            invoiceService.recordPayment(id, new RecordPaymentRequest(paid, PaymentMethod.CHECK, "1043", null), SEED);
        }
        return id;
    }

    private long secondPreparer() {
        String email = "preparer2@taxprep.test";
        return userRepository.findByEmail(email).orElseGet(() -> {
            AppUser user = new AppUser();
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode("Admin123!"));
            user.setRole(Role.PREPARER);
            user.setFullName("Jordan Lee");
            user.setCapacity(25);
            return userRepository.save(user);
        }).getId();
    }

    private long individual(String first, String last, String email, FilingStatus status, String last4, String city) {
        return clientService.create(new ClientRequest(ClientType.INDIVIDUAL, first, last, null, email,
            "+1 239 555 01" + last4.substring(2), null, city, "FL", "34102", status, last4, null)).id();
    }

    private long business(String first, String last, String name, String email, String last4) {
        return clientService.create(new ClientRequest(ClientType.BUSINESS, first, last, name, email,
            "+1 239 555 02" + last4.substring(2), null, "Fort Myers", "FL", "33901", null, last4, null)).id();
    }

    /** Opens an engagement and walks it through the real workflow up to the target status. */
    private long engagement(long clientId, String serviceCode, short year, Long preparerId, EngagementStatus target,
                            boolean extension) throws IOException {
        long serviceId = serviceRepository.findByCode(serviceCode).orElseThrow().getId();
        long id = engagementService.create(new CreateEngagementRequest(clientId, serviceId, year, preparerId, null), SEED).id();
        if (extension) {
            pastExtension(id);
        }
        List<EngagementStatus> path = List.of(EngagementStatus.LETTER_SENT, EngagementStatus.SIGNED,
            EngagementStatus.AWAITING_DOCS, EngagementStatus.IN_PREP, EngagementStatus.IN_REVIEW,
            EngagementStatus.READY_TO_FILE, EngagementStatus.FILED, EngagementStatus.ACCEPTED);
        for (EngagementStatus next : path) {
            if (target == EngagementStatus.DRAFT) {
                break;
            }
            if (next == EngagementStatus.IN_PREP) {
                collectAll(id);
            }
            if (next == EngagementStatus.IN_REVIEW && needsSignature(id)) {
                engagementService.setResult(id, new BigDecimal(RESULTS.getOrDefault(serviceCode, "640.00")));
            }
            if (next == EngagementStatus.FILED && needsSignature(id)) {
                engagementService.signReturn(id, "Return signed by the client on paper", SEED);
            }
            if (next == EngagementStatus.READY_TO_FILE) {
                reviewService.approve(id, "Looks good", "reviewer@taxprep.test");
            } else {
                engagementService.changeStatus(id, next, null, SEED);
            }
            if (next == target) {
                break;
            }
        }
        return id;
    }

    private boolean needsSignature(long engagementId) {
        return engagementRepository.findById(engagementId).orElseThrow().getService().needsReturnSignature();
    }

    /**
     * Last season's extension, as history: it was filed in time back then. setExtension would refuse it today
     * because the original deadline has passed, so the seed sets it directly.
     */
    private void pastExtension(long engagementId) {
        var e = engagementRepository.findById(engagementId).orElseThrow();
        e.setExtensionFiled(true);
        e.setDueDate(dueDates.dueDate(e.getService().getCode(), e.getService().getCategory().getCode(), e.getTaxYear(), true));
    }

    /** Every required document received and accepted. */
    private void collectAll(long engagementId) throws IOException {
        for (EngagementDocument d : documentRepository.findByEngagementIdOrderByIdAsc(engagementId)) {
            if (d.isRequired()) {
                attach(d, DocumentStatus.ACCEPTED);
            }
        }
    }

    /** First required document accepted, second waiting for review, the rest still requested. */
    private void partlyCollected(long engagementId) throws IOException {
        List<EngagementDocument> required = documentRepository.findByEngagementIdOrderByIdAsc(engagementId).stream()
            .filter(EngagementDocument::isRequired).toList();
        attach(required.get(0), DocumentStatus.ACCEPTED);
        attach(required.get(1), DocumentStatus.RECEIVED);
    }

    private void attach(EngagementDocument d, DocumentStatus status) throws IOException {
        d.setStorageKey(storage.store(new ByteArrayInputStream(SAMPLE_PDF)));
        d.setFileName(d.getDocumentType().name().toLowerCase() + "-sample.pdf");
        d.setContentType("application/pdf");
        d.setSizeBytes((long) SAMPLE_PDF.length);
        d.setUploadedBy(SEED);
        d.setUploadedAt(clock.instant());
        d.setStatus(status);
        if (status == DocumentStatus.ACCEPTED) {
            d.setReviewedBy(SEED);
            d.setReviewedAt(clock.instant());
        }
    }

    private java.time.LocalDate nextBusinessDay(java.time.LocalDate day) {
        java.time.LocalDate next = day.plusDays(1);
        while (!firmHours.isOpenOn(next.getDayOfWeek())) {
            next = next.plusDays(1);
        }
        return next;
    }
}
