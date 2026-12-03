package com.taxprep.api.service.impl;

import com.taxprep.api.dto.request.ClientRequest;
import com.taxprep.api.dto.response.ClientResponse;
import com.taxprep.api.entity.Client;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.mapper.ClientMapper;
import com.taxprep.api.repository.ClientRepository;
import com.taxprep.api.service.ClientService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ClientServiceImpl implements ClientService {

    private final ClientRepository clientRepository;
    private final ClientMapper clientMapper;

    @Override
    @Transactional
    public ClientResponse create(ClientRequest request) {
        if (clientRepository.existsByEmailIgnoreCase(request.email())) {
            throw new BusinessRuleException("A client with this email already exists");
        }
        Client client = clientMapper.toEntity(request);
        normalise(client);
        Client saved = clientRepository.save(client);
        log.info("Client {} created ({})", saved.getId(), saved.getClientType());
        return clientMapper.toResponse(saved);
    }

    @Override
    public ClientResponse getById(Long id) {
        return clientMapper.toResponse(findClient(id));
    }

    @Override
    public Page<ClientResponse> search(String query, ClientType type, Pageable pageable) {
        String q = query == null ? "" : query.trim();
        return clientRepository.search(q, type, pageable).map(clientMapper::toResponse);
    }

    @Override
    @Transactional
    public ClientResponse update(Long id, ClientRequest request) {
        Client client = findClient(id);
        if (client.isAnonymised()) {
            throw new BusinessRuleException("Anonymised clients cannot be edited");
        }
        if (!client.getEmail().equalsIgnoreCase(request.email())
                && clientRepository.existsByEmailIgnoreCase(request.email())) {
            throw new BusinessRuleException("A client with this email already exists");
        }
        // The API never returns the stored digits, so an edit form can't send them back: no digits means "keep".
        String keptTaxId = client.getTaxIdLast4();
        clientMapper.update(client, request);
        if (request.taxIdLast4() == null) {
            client.setTaxIdLast4(keptTaxId);
        }
        normalise(client);
        log.info("Client {} updated", id);
        return clientMapper.toResponse(client);
    }

    @Override
    @Transactional
    public void anonymise(Long id) {
        Client client = findClient(id);
        client.setFirstName("Anonymised");
        client.setLastName("Client");
        client.setBusinessName(null);
        client.setEmail("anonymised-" + id + "@deleted.invalid");
        client.setPhone(null);
        client.setStreet(null);
        client.setCity(null);
        client.setZip(null);
        client.setTaxIdLast4(null);
        client.setNotes(null);
        client.setAnonymised(true);
        if (client.getPortalUser() != null) {
            client.getPortalUser().setEnabled(false);
        }
        log.info("Client {} anonymised", id);
    }

    /** Emails are stored lower-case; individuals have no business name; businesses have no filing status. */
    private static void normalise(Client client) {
        client.setEmail(client.getEmail().trim().toLowerCase());
        if (client.getClientType() == ClientType.INDIVIDUAL) {
            client.setBusinessName(null);
        } else {
            client.setFilingStatus(null);
        }
    }

    private Client findClient(Long id) {
        return clientRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Client", id));
    }
}
