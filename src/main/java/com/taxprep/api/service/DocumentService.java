package com.taxprep.api.service;

import com.taxprep.api.dto.request.AddDocumentRequest;
import com.taxprep.api.dto.request.ReviewDocumentRequest;
import com.taxprep.api.dto.response.ChecklistResponse;
import com.taxprep.api.dto.response.DocumentResponse;
import com.taxprep.api.entity.Engagement;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface DocumentService {

    /** Copies the service's required documents onto a new engagement. */
    void createChecklist(Engagement engagement);

    ChecklistResponse checklist(Long engagementId);
    DocumentResponse addItem(Long engagementId, AddDocumentRequest request);
    DocumentResponse upload(Long documentId, MultipartFile file, String actor);
    StoredFile download(Long documentId);
    DocumentResponse review(Long documentId, ReviewDocumentRequest request, String actor);

    record StoredFile(Resource resource, String fileName, String contentType, long sizeBytes) {
    }
}
