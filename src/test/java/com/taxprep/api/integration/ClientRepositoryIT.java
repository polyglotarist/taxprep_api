package com.taxprep.api.integration;

import com.taxprep.api.TestcontainersConfiguration;
import com.taxprep.api.config.JpaAuditingConfig;
import com.taxprep.api.entity.Client;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.repository.ClientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;

/** The search query uses optional parameters, so it is checked against real PostgreSQL. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfiguration.class, JpaAuditingConfig.class})
class ClientRepositoryIT {

    @Autowired ClientRepository clientRepository;

    @BeforeEach
    void seed() {
        clientRepository.save(client(ClientType.INDIVIDUAL, "Maria", "Lopez", null, "maria@example.com"));
        clientRepository.save(client(ClientType.BUSINESS, "Dev", "Patel", "Patel Dental PLLC", "dev@pateldental.example"));
    }

    @Test
    void search_withoutFilters_returnsAll() {
        assertThat(clientRepository.search("", null, PageRequest.of(0, 10))).hasSize(2);
    }

    @Test
    void search_byBusinessNameIgnoringCase() {
        assertThat(clientRepository.search("dental", null, PageRequest.of(0, 10)))
                .extracting(Client::getLastName).containsExactly("Patel");
    }

    @Test
    void search_byTypeOnly() {
        assertThat(clientRepository.search("", ClientType.INDIVIDUAL, PageRequest.of(0, 10)))
                .extracting(Client::getFirstName).containsExactly("Maria");
    }

    @Test
    void search_byQueryAndTypeThatDoNotMatch_isEmpty() {
        assertThat(clientRepository.search("lopez", ClientType.BUSINESS, PageRequest.of(0, 10))).isEmpty();
    }

    @Test
    void existsByEmailIgnoreCase() {
        assertThat(clientRepository.existsByEmailIgnoreCase("MARIA@example.com")).isTrue();
    }

    @Test
    void search_withoutQueryButSorted_works() {
        // Regression: a null query plus a sort made PostgreSQL fail with "function lower(bytea) does not exist".
        assertThat(clientRepository.search("", null, PageRequest.of(0, 10, Sort.by("lastName"))))
                .extracting(Client::getLastName).containsExactly("Lopez", "Patel");
    }

    private static Client client(ClientType type, String first, String last, String business, String email) {
        Client c = new Client();
        c.setClientType(type);
        c.setFirstName(first);
        c.setLastName(last);
        c.setBusinessName(business);
        c.setEmail(email);
        return c;
    }
}
