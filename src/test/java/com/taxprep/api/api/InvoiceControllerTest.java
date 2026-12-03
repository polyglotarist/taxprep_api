package com.taxprep.api.api;

import com.taxprep.api.config.JwtConfig;
import com.taxprep.api.config.SecurityConfig;
import com.taxprep.api.controller.InvoiceController;
import com.taxprep.api.dto.response.InvoiceResponse;
import com.taxprep.api.enums.InvoiceStatus;
import com.taxprep.api.enums.LineType;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.service.InvoiceService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InvoiceController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(username = "front_desk@taxprep.test", roles = "FRONT_DESK")
class InvoiceControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean InvoiceService invoiceService;

    static InvoiceResponse invoice(InvoiceStatus status) {
        BigDecimal fee = new BigDecimal("275.00");
        return new InvoiceResponse(5L, "INV-2026-00001", 10L, 1L, "Maria Lopez", "1040", (short) 2025, status,
            null, null, false,
            List.of(new InvoiceResponse.Line(1L, LineType.SERVICE_FEE, "Form 1040", 1, fee, fee)),
            List.of(), fee, new BigDecimal("0.00"), fee, new BigDecimal("0.00"), fee, null);
    }

    @Test
    void create_returns201() throws Exception {
        when(invoiceService.create(any())).thenReturn(invoice(InvoiceStatus.DRAFT));

        mockMvc.perform(post("/api/v1/invoices").contentType(MediaType.APPLICATION_JSON).content("""
                {"engagementId":10}
                """))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "/api/v1/invoices/5"))
            .andExpect(jsonPath("$.invoiceNumber").value("INV-2026-00001"))
            .andExpect(jsonPath("$.balance").value(275.00));
    }

    @Test
    @WithMockUser(roles = "PREPARER")
    void create_asPreparer_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/invoices").contentType(MediaType.APPLICATION_JSON).content("""
                {"engagementId":10}
                """))
            .andExpect(status().isForbidden());
    }

    @Test
    void create_whenExists_returns409() throws Exception {
        when(invoiceService.create(any())).thenThrow(new BusinessRuleException("already has an invoice"));

        mockMvc.perform(post("/api/v1/invoices").contentType(MediaType.APPLICATION_JSON).content("""
                {"engagementId":10}
                """))
            .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(roles = "REVIEWER")
    void search_returnsPage() throws Exception {
        when(invoiceService.search(eq(InvoiceStatus.ISSUED), eq(1L), eq(null), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(invoice(InvoiceStatus.ISSUED))));

        mockMvc.perform(get("/api/v1/invoices").param("status", "ISSUED").param("clientId", "1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].status").value("ISSUED"));
    }

    @Test
    void getById_returns200() throws Exception {
        when(invoiceService.getById(5L)).thenReturn(invoice(InvoiceStatus.DRAFT));

        mockMvc.perform(get("/api/v1/invoices/5"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lines[0].lineType").value("SERVICE_FEE"));
    }

    @Test
    @WithMockUser(roles = "PREPARER")
    void addLine_asPreparer_returns200() throws Exception {
        when(invoiceService.addLine(eq(5L), any())).thenReturn(invoice(InvoiceStatus.DRAFT));

        mockMvc.perform(post("/api/v1/invoices/5/lines").contentType(MediaType.APPLICATION_JSON).content("""
                {"lineType":"EXTRA","description":"Schedule E","quantity":1,"unitPrice":95.00}
                """))
            .andExpect(status().isOk());
    }

    @Test
    void addLine_serviceFeeTypeAndBadValues_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/invoices/5/lines").contentType(MediaType.APPLICATION_JSON).content("""
                {"lineType":"SERVICE_FEE","description":"","quantity":0,"unitPrice":-1}
                """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.lineType").exists())
            .andExpect(jsonPath("$.fieldErrors.description").exists())
            .andExpect(jsonPath("$.fieldErrors.quantity").exists())
            .andExpect(jsonPath("$.fieldErrors.unitPrice").exists());
    }

    @Test
    void removeLine_returns200() throws Exception {
        when(invoiceService.removeLine(5L, 2L)).thenReturn(invoice(InvoiceStatus.DRAFT));

        mockMvc.perform(delete("/api/v1/invoices/5/lines/2")).andExpect(status().isOk());
    }

    @Test
    void issue_returns200() throws Exception {
        when(invoiceService.issue(5L)).thenReturn(invoice(InvoiceStatus.ISSUED));

        mockMvc.perform(post("/api/v1/invoices/5/issue"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ISSUED"));
    }

    @Test
    void recordPayment_passesCaller() throws Exception {
        when(invoiceService.recordPayment(eq(5L), any(), eq("front_desk@taxprep.test")))
            .thenReturn(invoice(InvoiceStatus.PAID));

        mockMvc.perform(post("/api/v1/invoices/5/payments").contentType(MediaType.APPLICATION_JSON).content("""
                {"amount":275.00,"method":"CARD","reference":"4242"}
                """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PAID"));
    }

    @Test
    void recordPayment_withFullCardNumberOrZero_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/invoices/5/payments").contentType(MediaType.APPLICATION_JSON).content("""
                {"amount":0,"method":"CARD","reference":"4242424242424242"}
                """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.amount").exists())
            .andExpect(jsonPath("$.fieldErrors.reference").value("for CARD must be the last 4 digits only"));
    }

    @Test
    void voidInvoice_asFrontDesk_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/invoices/5/void")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void voidInvoice_asAdmin_returns200() throws Exception {
        when(invoiceService.voidInvoice(5L)).thenReturn(invoice(InvoiceStatus.VOID));

        mockMvc.perform(post("/api/v1/invoices/5/void"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("VOID"));
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void getById_asClient_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/invoices/5")).andExpect(status().isForbidden());
    }
}
