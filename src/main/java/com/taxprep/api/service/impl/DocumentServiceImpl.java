package com.taxprep.api.service.impl;

import com.taxprep.api.dto.request.AddDocumentRequest;
import com.taxprep.api.dto.request.ReviewDocumentRequest;
import com.taxprep.api.dto.response.ChecklistResponse;
import com.taxprep.api.dto.response.DocumentResponse;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.EngagementDocument;
import com.taxprep.api.enums.DocumentStatus;
import com.taxprep.api.enums.DocumentType;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.mapper.DocumentMapper;
import com.taxprep.api.repository.EngagementDocumentRepository;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.repository.RequiredDocumentRepository;
import com.taxprep.api.service.DocumentService;
import com.taxprep.api.storage.FileStorage;
import com.taxprep.api.storage.FileTypeDetector;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentServiceImpl implements DocumentService {

    static final long MAX_BYTES = 10 * 1024 * 1024;

    /** Required items first, then in the order they were added. */
    private static final Comparator<EngagementDocument> REQUIRED_FIRST =
        Comparator.comparing(EngagementDocument::isRequired).reversed().thenComparing(EngagementDocument::getId);

    private final EngagementDocumentRepository documentRepository;
    private final RequiredDocumentRepository requiredRepository;
    private final EngagementRepository engagementRepository;
    private final FileStorage storage;
    private final DocumentMapper mapper;
    private final Clock clock;

    @Override
    @Transactional
    public void createChecklist(Engagement engagement) {
        List<EngagementDocument> items = requiredRepository.findByServiceIdOrderByIdAsc(engagement.getService().getId())
            .stream()
            .map(template -> item(engagement, template.getDocumentType(), template.getDescription(), template.isRequired()))
            .toList();
        documentRepository.saveAll(items);
        log.info("Engagement {} checklist created with {} items", engagement.getId(), items.size());
    }

    @Override
    public ChecklistResponse checklist(Long engagementId) {
        findEngagement(engagementId);
        List<EngagementDocument> items = documentRepository.findByEngagementIdOrderByIdAsc(engagementId).stream()
            .sorted(REQUIRED_FIRST)
            .toList();
        int required = (int) items.stream().filter(EngagementDocument::isRequired).count();
        int done = (int) items.stream().filter(d -> d.isRequired() && d.getStatus().isDone()).count();
        int percent = required == 0 ? 100 : done * 100 / required;
        return new ChecklistResponse(engagementId, items.stream().map(mapper::toResponse).toList(),
            required, done, percent, done == required);
    }

    @Override
    @Transactional
    public DocumentResponse addItem(Long engagementId, AddDocumentRequest request) {
        Engagement engagement = findOpenEngagement(engagementId);
        EngagementDocument saved = documentRepository.save(
            item(engagement, request.documentType(), request.description().trim(), request.required()));
        log.info("Engagement {} checklist item {} added", engagementId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Override
    @Transactional
    public DocumentResponse upload(Long documentId, MultipartFile file, String actor) {
        EngagementDocument document = find(documentId);
        requireOpen(document.getEngagement());
        if (!document.getStatus().acceptsUpload()) {
            throw new BusinessRuleException("Document " + documentId + " is " + document.getStatus()
                + "; files can be uploaded while REQUESTED or REJECTED");
        }
        if (file.isEmpty()) {
            throw new BusinessRuleException("The file is empty");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BusinessRuleException("Files can be at most 10 MB");
        }
        String contentType = detectType(file)
            .orElseThrow(() -> new BusinessRuleException("Only PDF, JPEG and PNG files are accepted"));

        String newKey;
        try (InputStream in = file.getInputStream()) {
            newKey = storage.store(in);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store upload", e);
        }
        // If the database update fails, remove the new file; once it commits, remove the replaced one.
        String oldKey = document.getStorageKey();
        afterTransaction(newKey, oldKey);

        document.setFileName(cleanFileName(file.getOriginalFilename()));
        document.setContentType(contentType);
        document.setSizeBytes(file.getSize());
        document.setStorageKey(newKey);
        document.setUploadedBy(actor);
        document.setUploadedAt(clock.instant());
        document.setStatus(DocumentStatus.RECEIVED);
        document.setRejectionReason(null);
        document.setReviewedBy(null);
        document.setReviewedAt(null);
        log.info("Document {} uploaded ({} bytes, {})", documentId, file.getSize(), contentType);
        return mapper.toResponse(document);
    }

    @Override
    public StoredFile download(Long documentId) {
        EngagementDocument document = find(documentId);
        if (document.getStorageKey() == null) {
            throw new ResourceNotFoundException("File for document", documentId);
        }
        return new StoredFile(storage.load(document.getStorageKey()), document.getFileName(),
            document.getContentType(), document.getSizeBytes());
    }

    @Override
    @Transactional
    public DocumentResponse review(Long documentId, ReviewDocumentRequest request, String actor) {
        EngagementDocument document = find(documentId);
        requireOpen(document.getEngagement());
        DocumentStatus status = document.getStatus();
        switch (request.decision()) {
            case ACCEPT -> {
                requireStatus(document, status == DocumentStatus.RECEIVED, "accepted");
                document.setStatus(DocumentStatus.ACCEPTED);
                document.setRejectionReason(null);
            }
            case REJECT -> {
                requireStatus(document, status == DocumentStatus.RECEIVED, "rejected");
                document.setStatus(DocumentStatus.REJECTED);
                document.setRejectionReason(request.reason().trim());
            }
            case WAIVE -> {
                requireStatus(document, status == DocumentStatus.REQUESTED || status == DocumentStatus.REJECTED, "waived");
                document.setStatus(DocumentStatus.WAIVED);
                document.setRejectionReason(request.reason() == null ? null : request.reason().trim());
            }
        }
        document.setReviewedBy(actor);
        document.setReviewedAt(clock.instant());
        log.info("Document {} {} -> {}", documentId, status, document.getStatus());
        return mapper.toResponse(document);
    }

    private static void requireStatus(EngagementDocument document, boolean allowed, String verb) {
        if (!allowed) {
            throw new BusinessRuleException("Document " + document.getId() + " is " + document.getStatus()
                + " and cannot be " + verb);
        }
    }

    private static Optional<String> detectType(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            return FileTypeDetector.detect(in.readNBytes(8));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read upload", e);
        }
    }

    /** Keeps only the last path segment and safe characters; the name is shown to people, never used on disk. */
    static String cleanFileName(String original) {
        if (original == null || original.isBlank()) {
            return "document";
        }
        String name = original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[^A-Za-z0-9._ ()-]", "_").trim();
        if (name.isEmpty()) {
            return "document";
        }
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }

    private void afterTransaction(String newKey, String oldKey) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    if (oldKey != null) {
                        storage.delete(oldKey);
                    }
                } else {
                    storage.delete(newKey);
                }
            }
        });
    }

    private static EngagementDocument item(Engagement engagement, DocumentType type,
                                           String description, boolean required) {
        EngagementDocument d = new EngagementDocument();
        d.setEngagement(engagement);
        d.setDocumentType(type);
        d.setDescription(description);
        d.setRequired(required);
        d.setStatus(DocumentStatus.REQUESTED);
        return d;
    }

    private static void requireOpen(Engagement engagement) {
        if (engagement.getStatus().isClosedForFiling()) {
            throw new BusinessRuleException("Engagement " + engagement.getId() + " is " + engagement.getStatus());
        }
    }

    private Engagement findEngagement(Long id) {
        return engagementRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Engagement", id));
    }

    private Engagement findOpenEngagement(Long id) {
        Engagement engagement = findEngagement(id);
        requireOpen(engagement);
        return engagement;
    }

    private EngagementDocument find(Long id) {
        return documentRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Document", id));
    }
}
