package com.taxprep.api.service;

import com.taxprep.api.entity.Engagement;
import com.taxprep.api.enums.TestCard;
import com.taxprep.api.dto.request.AddInvoiceLineRequest;
import com.taxprep.api.dto.request.CreateInvoiceRequest;
import com.taxprep.api.dto.request.RecordPaymentRequest;
import com.taxprep.api.dto.response.InvoiceResponse;
import com.taxprep.api.enums.InvoiceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface InvoiceService {
    InvoiceResponse create(CreateInvoiceRequest request);
    InvoiceResponse getById(Long id);
    Page<InvoiceResponse> search(InvoiceStatus status, Long clientId, Long engagementId, Pageable pageable);
    InvoiceResponse addLine(Long invoiceId, AddInvoiceLineRequest request);
    InvoiceResponse removeLine(Long invoiceId, Long lineId);
    InvoiceResponse issue(Long invoiceId);
    InvoiceResponse recordPayment(Long invoiceId, RecordPaymentRequest request, String actor);
    InvoiceResponse voidInvoice(Long invoiceId);
    /** Filing is when the client gets the bill: issues the draft invoice, or creates one from the agreed fee. */
    void issueForFiledWork(Engagement engagement);
    /** Pays the whole balance with a card, online. The caller has checked that the invoice is the client's own. */
    InvoiceResponse payOnline(Long invoiceId, TestCard card, String loginEmail);
}
