package com.taxprep.api.unit;

import com.taxprep.api.dto.request.ClientRequest;
import com.taxprep.api.dto.response.ClientResponse;
import com.taxprep.api.entity.Client;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.enums.FilingStatus;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.mapper.ClientMapper;
import com.taxprep.api.repository.ClientRepository;
import com.taxprep.api.service.impl.ClientServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClientServiceImplTest {

    @Mock ClientRepository clientRepository;
    @Spy ClientMapper clientMapper = Mappers.getMapper(ClientMapper.class);
    @InjectMocks ClientServiceImpl clientService;

    static ClientRequest individual(String email) {
        return new ClientRequest(ClientType.INDIVIDUAL, "Maria", "Lopez", "Ignored LLC", email, null,
                null, "Naples", "FL", "34102", FilingStatus.SINGLE, "4321", null);
    }

    static ClientRequest business(String email) {
        return new ClientRequest(ClientType.BUSINESS, "Dev", "Patel", "Patel Dental PLLC", email, null,
                null, null, null, null, FilingStatus.SINGLE, "9876", null);
    }

    static Client stored(String email) {
        Client c = new Client();
        c.setId(1L);
        c.setClientType(ClientType.INDIVIDUAL);
        c.setFirstName("Maria");
        c.setLastName("Lopez");
        c.setEmail(email);
        c.setTaxIdLast4("4321");
        return c;
    }

    @Test
    void create_individual_masksSsnAndDropsBusinessName() {
        when(clientRepository.existsByEmailIgnoreCase(any())).thenReturn(false);
        when(clientRepository.save(any(Client.class))).thenAnswer(inv -> inv.getArgument(0));

        ClientResponse response = clientService.create(individual(" Maria.Lopez@Example.com "));

        assertThat(response.email()).isEqualTo("maria.lopez@example.com");
        assertThat(response.businessName()).isNull();
        assertThat(response.displayName()).isEqualTo("Maria Lopez");
        assertThat(response.maskedTaxId()).isEqualTo("***-**-4321");
        assertThat(response.filingStatus()).isEqualTo(FilingStatus.SINGLE);
    }

    @Test
    void create_business_masksEinAndDropsFilingStatus() {
        when(clientRepository.existsByEmailIgnoreCase(any())).thenReturn(false);
        when(clientRepository.save(any(Client.class))).thenAnswer(inv -> inv.getArgument(0));

        ClientResponse response = clientService.create(business("dev@pateldental.example"));

        assertThat(response.displayName()).isEqualTo("Patel Dental PLLC");
        assertThat(response.maskedTaxId()).isEqualTo("**-***9876");
        assertThat(response.filingStatus()).isNull();
    }

    @Test
    void create_whenEmailTaken_throws409() {
        when(clientRepository.existsByEmailIgnoreCase("maria@example.com")).thenReturn(true);

        assertThatThrownBy(() -> clientService.create(individual("maria@example.com")))
                .isInstanceOf(BusinessRuleException.class);
        verify(clientRepository, never()).save(any());
    }

    @Test
    void update_changesFields() {
        when(clientRepository.findById(1L)).thenReturn(Optional.of(stored("maria@example.com")));

        ClientResponse response = clientService.update(1L, individual("maria@example.com"));

        assertThat(response.city()).isEqualTo("Naples");
    }

    @Test
    void update_toEmailOfAnotherClient_throws409() {
        when(clientRepository.findById(1L)).thenReturn(Optional.of(stored("maria@example.com")));
        when(clientRepository.existsByEmailIgnoreCase("taken@example.com")).thenReturn(true);

        assertThatThrownBy(() -> clientService.update(1L, individual("taken@example.com")))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void update_whenAnonymised_throws409() {
        Client client = stored("anonymised-1@deleted.invalid");
        client.setAnonymised(true);
        when(clientRepository.findById(1L)).thenReturn(Optional.of(client));

        assertThatThrownBy(() -> clientService.update(1L, individual("maria@example.com")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Anonymised");
    }

    @Test
    void anonymise_wipesPersonalDataButKeepsTheRow() {
        Client client = stored("maria@example.com");
        client.setPhone("+1 239 555 0188");
        client.setNotes("Two dependents");
        when(clientRepository.findById(1L)).thenReturn(Optional.of(client));

        clientService.anonymise(1L);

        assertThat(client.isAnonymised()).isTrue();
        assertThat(client.getEmail()).isEqualTo("anonymised-1@deleted.invalid");
        assertThat(client.getTaxIdLast4()).isNull();
        assertThat(client.getPhone()).isNull();
        assertThat(client.getNotes()).isNull();
        verify(clientRepository, never()).delete(any());
    }

    @Test
    void search_trimsQueryAndTreatsBlankAsEmpty() {
        when(clientRepository.search(any(), any(), any(Pageable.class))).thenReturn(Page.empty());

        clientService.search("  lop ", ClientType.INDIVIDUAL, PageRequest.of(0, 10));
        clientService.search("   ", null, PageRequest.of(0, 10));

        verify(clientRepository).search(eq("lop"), eq(ClientType.INDIVIDUAL), any(Pageable.class));
        verify(clientRepository).search(eq(""), isNull(), any(Pageable.class));
    }

    @Test
    void getById_whenMissing_throwsNotFound() {
        when(clientRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> clientService.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getById_withoutTaxId_hasNoMask() {
        Client client = stored("maria@example.com");
        client.setTaxIdLast4(null);
        when(clientRepository.findById(1L)).thenReturn(Optional.of(client));

        assertThat(clientService.getById(1L).maskedTaxId()).isNull();
    }

    @Test
    void update_withoutTaxId_keepsTheDigitsOnFile() {
        Client client = stored("maria@example.com");
        when(clientRepository.findById(1L)).thenReturn(Optional.of(client));
        ClientRequest withoutDigits = new ClientRequest(ClientType.INDIVIDUAL, "Maria", "Lopez", null, "maria@example.com",
                null, null, "Naples", "FL", null, null, null, null);

        ClientResponse response = clientService.update(1L, withoutDigits);

        assertThat(client.getTaxIdLast4()).isEqualTo("4321");
        assertThat(response.maskedTaxId()).isEqualTo("***-**-4321");
    }

    @Test
    void update_withNewTaxId_replacesIt() {
        when(clientRepository.findById(1L)).thenReturn(Optional.of(stored("maria@example.com")));
        ClientRequest withDigits = new ClientRequest(ClientType.INDIVIDUAL, "Maria", "Lopez", null, "maria@example.com",
                null, null, null, null, null, null, "9999", null);

        assertThat(clientService.update(1L, withDigits).maskedTaxId()).isEqualTo("***-**-9999");
    }
}
