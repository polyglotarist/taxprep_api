package com.taxprep.api.service;

import com.taxprep.api.dto.request.QuoteEstimateRequest;
import com.taxprep.api.dto.request.RequestEstimateRequest;
import com.taxprep.api.dto.response.EstimateResponse;
import com.taxprep.api.dto.response.TaxServiceResponse;
import com.taxprep.api.dto.response.portal.PortalEstimateResponse;
import com.taxprep.api.entity.Client;

import java.util.List;

public interface EstimateService {
    /** What a new client can ask for: active services, without extensions (those belong to an existing return). */
    List<TaxServiceResponse> publicServices();

    /** Requests waiting for the firm or for the client's answer, oldest first. */
    List<EstimateResponse> open();
    EstimateResponse quote(Long id, QuoteEstimateRequest request, String actor);
    EstimateResponse close(Long id, String reason, String actor);

    /** Client side. PortalService passes the signed-in client; another client's request is "not found". */
    List<PortalEstimateResponse> forClient(Client client);
    PortalEstimateResponse request(Client client, RequestEstimateRequest request);
    PortalEstimateResponse accept(Client client, Long id, String loginEmail);
    PortalEstimateResponse decline(Client client, Long id);
}
