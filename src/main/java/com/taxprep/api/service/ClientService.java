package com.taxprep.api.service;

import com.taxprep.api.dto.request.ClientRequest;
import com.taxprep.api.dto.response.ClientResponse;
import com.taxprep.api.enums.ClientType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ClientService {
    ClientResponse create(ClientRequest request);
    ClientResponse getById(Long id);
    Page<ClientResponse> search(String query, ClientType type, Pageable pageable);
    ClientResponse update(Long id, ClientRequest request);
    void anonymise(Long id);
}
