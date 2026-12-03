package com.taxprep.api.unit;

import com.taxprep.api.dto.request.AddDocumentRequest;
import com.taxprep.api.dto.request.ReviewDocumentRequest;
import com.taxprep.api.dto.response.ChecklistResponse;
import com.taxprep.api.dto.response.DocumentResponse;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.EngagementDocument;
import com.taxprep.api.entity.RequiredDocument;
import com.taxprep.api.entity.TaxService;
import com.taxprep.api.enums.DocumentStatus;
import com.taxprep.api.enums.DocumentType;
import com.taxprep.api.enums.EngagementStatus;
import com.taxprep.api.enums.ReviewDecision;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.mapper.DocumentMapper;
import com.taxprep.api.repository.EngagementDocumentRepository;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.repository.RequiredDocumentRepository;
import com.taxprep.api.service.DocumentService;
import com.taxprep.api.service.impl.DocumentServiceImpl;
import com.taxprep.api.storage.FileStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentServiceImplTest {

    static final Instant NOW = Instant.parse("2026-02-10T15:00:00Z");
    static final byte[] PDF = "%PDF-1.4 w2".getBytes();

    @Mock EngagementDocumentRepository documentRepository;
    @Mock RequiredDocumentRepository requiredRepository;
    @Mock EngagementRepository engagementRepository;
    @Mock FileStorage storage;

    DocumentServiceImpl service;
    Engagement engagement;

    @BeforeEach
    void setUp() {
        service = new DocumentServiceImpl(documentRepository, requiredRepository, engagementRepository, storage,
            Mappers.getMapper(DocumentMapper.class), Clock.fixed(NOW, ZoneOffset.UTC));
        TaxService form1040 = new TaxService();
        form1040.setId(1L);
        engagement = new Engagement();
        engagement.setId(10L);
        engagement.setService(form1040);
        engagement.setStatus(EngagementStatus.AWAITING_DOCS);
    }

    private EngagementDocument doc(long id, DocumentStatus status, boolean required) {
        EngagementDocument d = new EngagementDocument();
        d.setId(id);
        d.setEngagement(engagement);
        d.setDocumentType(DocumentType.W2);
        d.setDescription("W-2");
        d.setRequired(required);
        d.setStatus(status);
        return d;
    }

    private EngagementDocument stored(DocumentStatus status) {
        EngagementDocument d = doc(5L, status, true);
        when(documentRepository.findById(5L)).thenReturn(Optional.of(d));
        return d;
    }

    @Test
    void createChecklist_copiesTheServiceTemplate() {
        RequiredDocument w2 = new RequiredDocument();
        w2.setDocumentType(DocumentType.W2);
        w2.setDescription("W-2 from every employer");
        w2.setRequired(true);
        when(requiredRepository.findByServiceIdOrderByIdAsc(1L)).thenReturn(List.of(w2));

        service.createChecklist(engagement);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<EngagementDocument>> saved = ArgumentCaptor.forClass(List.class);
        verify(documentRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).singleElement().satisfies(d -> {
            assertThat(d.getStatus()).isEqualTo(DocumentStatus.REQUESTED);
            assertThat(d.isRequired()).isTrue();
            assertThat(d.getEngagement()).isSameAs(engagement);
        });
    }

    @Test
    void checklist_countsOnlyRequiredItemsAndListsThemFirst() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement));
        when(documentRepository.findByEngagementIdOrderByIdAsc(10L)).thenReturn(List.of(
            doc(1, DocumentStatus.REQUESTED, false),
            doc(2, DocumentStatus.ACCEPTED, true),
            doc(3, DocumentStatus.WAIVED, true),
            doc(4, DocumentStatus.RECEIVED, true)));

        ChecklistResponse checklist = service.checklist(10L);

        assertThat(checklist.items()).extracting(DocumentResponse::id).containsExactly(2L, 3L, 4L, 1L);
        assertThat(checklist.requiredCount()).isEqualTo(3);
        assertThat(checklist.requiredDone()).isEqualTo(2);
        assertThat(checklist.percentComplete()).isEqualTo(66);
        assertThat(checklist.complete()).isFalse();
    }

    @Test
    void checklist_withNoRequiredItems_isComplete() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement));
        when(documentRepository.findByEngagementIdOrderByIdAsc(10L)).thenReturn(List.of());

        ChecklistResponse checklist = service.checklist(10L);

        assertThat(checklist.percentComplete()).isEqualTo(100);
        assertThat(checklist.complete()).isTrue();
    }

    @Test
    void checklist_unknownEngagement_throws404() {
        when(engagementRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.checklist(99L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void addItem_onFiledEngagement_throws409() {
        engagement.setStatus(EngagementStatus.FILED);
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement));

        assertThatThrownBy(() -> service.addItem(10L, new AddDocumentRequest(DocumentType.OTHER, "x", true)))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void addItem_savesRequestedItem() {
        when(engagementRepository.findById(10L)).thenReturn(Optional.of(engagement));
        when(documentRepository.save(any(EngagementDocument.class))).thenAnswer(inv -> inv.getArgument(0));

        DocumentResponse response = service.addItem(10L,
            new AddDocumentRequest(DocumentType.OTHER, " Closing statement ", false));

        assertThat(response.status()).isEqualTo(DocumentStatus.REQUESTED);
        assertThat(response.description()).isEqualTo("Closing statement");
        assertThat(response.required()).isFalse();
    }

    @Test
    void upload_storesFileAndMarksReceived() throws IOException {
        stored(DocumentStatus.REQUESTED);
        when(storage.store(any(InputStream.class))).thenReturn("key-1");

        DocumentResponse response = service.upload(5L,
            new MockMultipartFile("file", "C:\\Users\\maria\\W-2 <2025>.pdf", "text/plain", PDF), "fd");

        assertThat(response.status()).isEqualTo(DocumentStatus.RECEIVED);
        assertThat(response.fileName()).isEqualTo("W-2 _2025_.pdf");
        assertThat(response.contentType()).isEqualTo("application/pdf");   // from the bytes, not the browser
        assertThat(response.sizeBytes()).isEqualTo(PDF.length);
        assertThat(response.uploadedBy()).isEqualTo("fd");
        assertThat(response.uploadedAt()).isEqualTo(NOW);
    }

    @Test
    void upload_afterRejection_clearsTheReason() throws IOException {
        EngagementDocument d = stored(DocumentStatus.REJECTED);
        d.setRejectionReason("Blurry");
        d.setStorageKey("old-key");
        when(storage.store(any(InputStream.class))).thenReturn("new-key");

        DocumentResponse response = service.upload(5L, new MockMultipartFile("file", "w2.pdf", null, PDF), "fd");

        assertThat(response.status()).isEqualTo(DocumentStatus.RECEIVED);
        assertThat(response.rejectionReason()).isNull();
        assertThat(d.getStorageKey()).isEqualTo("new-key");
    }

    @Test
    void upload_disguisedFile_throws409AndStoresNothing() throws IOException {
        stored(DocumentStatus.REQUESTED);

        assertThatThrownBy(() -> service.upload(5L,
                new MockMultipartFile("file", "w2.pdf", "application/pdf", "MZ-not-a-pdf".getBytes()), "fd"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("PDF, JPEG and PNG");
        verify(storage, never()).store(any());
    }

    @Test
    void upload_emptyFile_throws409() {
        stored(DocumentStatus.REQUESTED);

        assertThatThrownBy(() -> service.upload(5L, new MockMultipartFile("file", "w2.pdf", null, new byte[0]), "fd"))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void upload_whenAlreadyAccepted_throws409() {
        stored(DocumentStatus.ACCEPTED);

        assertThatThrownBy(() -> service.upload(5L, new MockMultipartFile("file", "w2.pdf", null, PDF), "fd"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("REQUESTED or REJECTED");
    }

    @Test
    void download_returnsStoredBytes() {
        EngagementDocument d = stored(DocumentStatus.RECEIVED);
        d.setStorageKey("key-1");
        d.setFileName("w2.pdf");
        d.setContentType("application/pdf");
        d.setSizeBytes(11L);
        when(storage.load("key-1")).thenReturn(new ByteArrayResource(PDF));

        DocumentService.StoredFile file = service.download(5L);

        assertThat(file.fileName()).isEqualTo("w2.pdf");
        assertThat(file.contentType()).isEqualTo("application/pdf");
    }

    @Test
    void download_withoutFile_throws404() {
        stored(DocumentStatus.REQUESTED);

        assertThatThrownBy(() -> service.download(5L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void review_acceptReceived() {
        stored(DocumentStatus.RECEIVED);

        DocumentResponse response = service.review(5L, new ReviewDocumentRequest(ReviewDecision.ACCEPT, null), "p");

        assertThat(response.status()).isEqualTo(DocumentStatus.ACCEPTED);
        assertThat(response.reviewedBy()).isEqualTo("p");
        assertThat(response.reviewedAt()).isEqualTo(NOW);
    }

    @Test
    void review_rejectKeepsTrimmedReason() {
        stored(DocumentStatus.RECEIVED);

        DocumentResponse response = service.review(5L,
            new ReviewDocumentRequest(ReviewDecision.REJECT, " Page 2 missing "), "p");

        assertThat(response.status()).isEqualTo(DocumentStatus.REJECTED);
        assertThat(response.rejectionReason()).isEqualTo("Page 2 missing");
    }

    @Test
    void review_acceptBeforeUpload_throws409() {
        stored(DocumentStatus.REQUESTED);

        assertThatThrownBy(() -> service.review(5L, new ReviewDocumentRequest(ReviewDecision.ACCEPT, null), "p"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("cannot be accepted");
    }

    @Test
    void review_rejectBeforeUpload_throws409() {
        stored(DocumentStatus.REQUESTED);

        assertThatThrownBy(() -> service.review(5L, new ReviewDocumentRequest(ReviewDecision.REJECT, "x"), "p"))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void review_waiveRequested() {
        stored(DocumentStatus.REQUESTED);

        assertThat(service.review(5L, new ReviewDocumentRequest(ReviewDecision.WAIVE, "No mortgage"), "p").status())
            .isEqualTo(DocumentStatus.WAIVED);
    }

    @Test
    void review_waiveReceived_throws409() {
        stored(DocumentStatus.RECEIVED);

        assertThatThrownBy(() -> service.review(5L, new ReviewDocumentRequest(ReviewDecision.WAIVE, null), "p"))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void review_onCanceledEngagement_throws409() {
        engagement.setStatus(EngagementStatus.CANCELED);
        stored(DocumentStatus.RECEIVED);

        assertThatThrownBy(() -> service.review(5L, new ReviewDocumentRequest(ReviewDecision.ACCEPT, null), "p"))
            .isInstanceOf(BusinessRuleException.class);
    }
}
