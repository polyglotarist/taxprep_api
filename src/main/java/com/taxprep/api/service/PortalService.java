package com.taxprep.api.service;

import com.taxprep.api.dto.request.RequestEstimateRequest;
import com.taxprep.api.dto.response.portal.PortalEstimateResponse;
import com.taxprep.api.enums.TestCard;
import com.taxprep.api.dto.response.MessageResponse;
import com.taxprep.api.dto.response.portal.PortalAppointmentResponse;
import com.taxprep.api.dto.response.portal.PortalDocumentResponse;
import com.taxprep.api.dto.response.portal.PortalEngagementResponse;
import com.taxprep.api.dto.response.portal.PortalInvoiceResponse;
import com.taxprep.api.dto.response.portal.PortalProfileResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Client side. Every method takes the signed-in login's email and only ever touches that client's data;
 * anything belonging to someone else is reported as not found.
 */
public interface PortalService {
    PortalProfileResponse me(String loginEmail);
    List<PortalEngagementResponse> engagements(String loginEmail);
    PortalEngagementResponse signLetter(String loginEmail, Long engagementId, String fullName);
    PortalEngagementResponse signReturn(String loginEmail, Long engagementId, String fullName);
    List<PortalEstimateResponse> estimates(String loginEmail);
    PortalEstimateResponse requestEstimate(String loginEmail, RequestEstimateRequest request);
    PortalEstimateResponse acceptEstimate(String loginEmail, Long estimateId);
    PortalEstimateResponse declineEstimate(String loginEmail, Long estimateId);
    PortalInvoiceResponse pay(String loginEmail, Long invoiceId, TestCard card);
    List<PortalDocumentResponse> documents(String loginEmail, Long engagementId);
    PortalDocumentResponse upload(String loginEmail, Long documentId, MultipartFile file);
    DocumentService.StoredFile download(String loginEmail, Long documentId);
    List<PortalInvoiceResponse> invoices(String loginEmail);
    List<MessageResponse> messages(String loginEmail, Long engagementId);
    MessageResponse sendMessage(String loginEmail, Long engagementId, String body);
    List<PortalAppointmentResponse> appointments(String loginEmail);
    List<java.time.Instant> slots(String loginEmail, Long engagementId, java.time.LocalDate date, int minutes);
    PortalAppointmentResponse book(String loginEmail, Long engagementId, java.time.Instant startsAt, int minutes, String topic);
    PortalAppointmentResponse cancelAppointment(String loginEmail, Long appointmentId);
}
