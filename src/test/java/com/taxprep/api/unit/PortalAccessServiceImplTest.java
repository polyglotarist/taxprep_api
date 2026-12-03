package com.taxprep.api.unit;

import com.taxprep.api.dto.request.PortalAccessRequest;
import com.taxprep.api.dto.response.ClientResponse;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.Client;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.enums.Role;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.mapper.ClientMapper;
import com.taxprep.api.repository.AppUserRepository;
import com.taxprep.api.repository.ClientRepository;
import com.taxprep.api.service.impl.PortalAccessServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

@ExtendWith(MockitoExtension.class)
class PortalAccessServiceImplTest {

    @Mock ClientRepository clientRepository;
    @Mock AppUserRepository userRepository;
    final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    PortalAccessServiceImpl service;
    Client maria;

    @BeforeEach
    void setUp() {
        service = new PortalAccessServiceImpl(clientRepository, userRepository, encoder, Mappers.getMapper(ClientMapper.class));
        maria = new Client();
        maria.setId(1L);
        maria.setClientType(ClientType.INDIVIDUAL);
        maria.setFirstName("Maria");
        maria.setLastName("Lopez");
        maria.setEmail("maria@example.com");
    }

    @Test
    void grant_createsEnabledClientLoginWithHashedPassword() {
        when(clientRepository.findById(1L)).thenReturn(Optional.of(maria));

        ClientResponse response = service.grant(1L, new PortalAccessRequest(" Maria@Example.com ", "Welcome2026"));

        ArgumentCaptor<AppUser> saved = ArgumentCaptor.forClass(AppUser.class);
        verify(userRepository).save(saved.capture());
        AppUser login = saved.getValue();
        assertThat(login.getRole()).isEqualTo(Role.CLIENT);
        assertThat(login.getEmail()).isEqualTo("maria@example.com");
        assertThat(encoder.matches("Welcome2026", login.getPasswordHash())).isTrue();
        assertThat(maria.getPortalUser()).isSameAs(login);
        assertThat(response.portalEmail()).isEqualTo("maria@example.com");
    }

    @Test
    void grant_whenEmailBelongsToAnotherLogin_throws409() {
        when(clientRepository.findById(1L)).thenReturn(Optional.of(maria));
        when(userRepository.existsByEmail("admin@taxprep.test")).thenReturn(true);

        assertThatThrownBy(() -> service.grant(1L, new PortalAccessRequest("admin@taxprep.test", "Welcome2026")))
            .isInstanceOf(BusinessRuleException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void grant_again_reEnablesAndResetsPassword() {
        AppUser existing = new AppUser();
        existing.setEmail("maria@example.com");
        existing.setRole(Role.CLIENT);
        existing.setEnabled(false);
        maria.setPortalUser(existing);
        when(clientRepository.findById(1L)).thenReturn(Optional.of(maria));

        service.grant(1L, new PortalAccessRequest("maria@example.com", "NewPass2027"));

        assertThat(existing.isEnabled()).isTrue();
        assertThat(encoder.matches("NewPass2027", existing.getPasswordHash())).isTrue();
    }

    @Test
    void grant_forAnonymisedClient_throws409() {
        maria.setAnonymised(true);
        when(clientRepository.findById(1L)).thenReturn(Optional.of(maria));

        assertThatThrownBy(() -> service.grant(1L, new PortalAccessRequest("m@example.com", "Welcome2026")))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void revoke_disablesTheLogin() {
        AppUser login = new AppUser();
        login.setEmail("maria@example.com");
        maria.setPortalUser(login);
        when(clientRepository.findById(1L)).thenReturn(Optional.of(maria));

        ClientResponse response = service.revoke(1L);

        assertThat(login.isEnabled()).isFalse();
        assertThat(response.portalEmail()).isNull();
    }

    @Test
    void revoke_withoutAccess_throws409() {
        when(clientRepository.findById(1L)).thenReturn(Optional.of(maria));

        assertThatThrownBy(() -> service.revoke(1L)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void unknownClient_throws404() {
        when(clientRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.revoke(9L)).isInstanceOf(ResourceNotFoundException.class);
    }
}
