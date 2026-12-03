package com.taxprep.api.service;

import com.taxprep.api.dto.request.PortalAccessRequest;
import com.taxprep.api.dto.response.ClientResponse;

/** Staff side: give a client a portal login, or turn it off. */
public interface PortalAccessService {
    ClientResponse grant(Long clientId, PortalAccessRequest request);
    ClientResponse revoke(Long clientId);
}
