package com.taxprep.api.service.impl;

import com.taxprep.api.dto.request.SignUpRequest;
import com.taxprep.api.dto.response.LoginResponse;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.Client;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.enums.Role;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.repository.AppUserRepository;
import com.taxprep.api.repository.ClientRepository;
import com.taxprep.api.security.TokenService;
import com.taxprep.api.service.SignUpService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class SignUpServiceImpl implements SignUpService {

    private final AppUserRepository userRepository;
    private final ClientRepository clientRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    /**
     * An email the firm already has on file is refused, never linked: the app doesn't verify emails, so linking
     * would let anyone who knows a client's address open that client's tax file. Staff give those clients access.
     */
    @Override
    public LoginResponse signUp(SignUpRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(email) || clientRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessRuleException("We already have this email on file. Sign in, or call the office to get "
                + "portal access");
        }
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setRole(Role.CLIENT);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        userRepository.save(user);

        Client client = new Client();
        client.setClientType(request.clientType());
        client.setFirstName(request.firstName().trim());
        client.setLastName(request.lastName().trim());
        client.setBusinessName(request.clientType() == ClientType.BUSINESS ? request.businessName().trim() : null);
        client.setEmail(email);
        client.setPhone(request.phone() == null || request.phone().isBlank() ? null : request.phone().trim());
        client.setPortalUser(user);
        Client saved = clientRepository.save(client);
        log.info("Client {} signed up ({})", saved.getId(), saved.getClientType());
        return tokenService.issue(user);
    }
}
