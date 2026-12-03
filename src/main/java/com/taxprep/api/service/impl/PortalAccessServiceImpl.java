package com.taxprep.api.service.impl;

import com.taxprep.api.dto.request.PortalAccessRequest;
import com.taxprep.api.dto.response.ClientResponse;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.Client;
import com.taxprep.api.enums.Role;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.mapper.ClientMapper;
import com.taxprep.api.repository.AppUserRepository;
import com.taxprep.api.repository.ClientRepository;
import com.taxprep.api.service.PortalAccessService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PortalAccessServiceImpl implements PortalAccessService {

    private final ClientRepository clientRepository;
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ClientMapper clientMapper;

    @Override
    public ClientResponse grant(Long clientId, PortalAccessRequest request) {
        Client client = find(clientId);
        if (client.isAnonymised()) {
            throw new BusinessRuleException("Client " + clientId + " is anonymised");
        }
        String email = request.email().trim().toLowerCase();
        AppUser user = client.getPortalUser();
        if (user == null) {
            if (userRepository.existsByEmail(email)) {
                throw new BusinessRuleException("That email is already used by another login");
            }
            user = new AppUser();
            user.setRole(Role.CLIENT);
            client.setPortalUser(user);
        } else if (!user.getEmail().equals(email) && userRepository.existsByEmail(email)) {
            throw new BusinessRuleException("That email is already used by another login");
        }
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setEnabled(true);
        userRepository.save(user);
        log.info("Client {} portal access granted (user {})", clientId, user.getId());
        return clientMapper.toResponse(client);
    }

    @Override
    public ClientResponse revoke(Long clientId) {
        Client client = find(clientId);
        if (client.getPortalUser() == null || !client.getPortalUser().isEnabled()) {
            throw new BusinessRuleException("Client " + clientId + " has no active portal access");
        }
        client.getPortalUser().setEnabled(false);
        log.info("Client {} portal access turned off", clientId);
        return clientMapper.toResponse(client);
    }

    private Client find(Long id) {
        return clientRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Client", id));
    }
}
