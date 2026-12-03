package com.taxprep.api.integration;

import com.taxprep.api.TestcontainersConfiguration;
import com.taxprep.api.config.JpaAuditingConfig;
import com.taxprep.api.entity.Client;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.TaxService;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.enums.EngagementStatus;
import com.taxprep.api.repository.ClientRepository;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.repository.TaxServiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Checks the partial unique index and the optional-filter search against real PostgreSQL. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfiguration.class, JpaAuditingConfig.class})
class EngagementRepositoryIT {

    @Autowired EngagementRepository engagementRepository;
    @Autowired ClientRepository clientRepository;
    @Autowired TaxServiceRepository serviceRepository;

    Client maria;
    TaxService form1040;

    @BeforeEach
    void seed() {
        maria = new Client();
        maria.setClientType(ClientType.INDIVIDUAL);
        maria.setFirstName("Maria");
        maria.setLastName("Lopez");
        maria.setEmail("maria@example.com");
        maria = clientRepository.save(maria);
        form1040 = serviceRepository.findByCode("1040").orElseThrow();
    }

    private Engagement engagement(EngagementStatus status) {
        Engagement e = new Engagement();
        e.setClient(maria);
        e.setService(form1040);
        e.setTaxYear((short) 2025);
        e.setStatus(status);
        e.setQuotedFee(new BigDecimal("275.00"));
        return e;
    }

    @Test
    void secondLiveEngagementForSameClientServiceAndYear_isRejectedByTheDatabase() {
        engagementRepository.saveAndFlush(engagement(EngagementStatus.DRAFT));

        assertThatThrownBy(() -> engagementRepository.saveAndFlush(engagement(EngagementStatus.DRAFT)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void canceledEngagement_doesNotBlockANewOne() {
        engagementRepository.saveAndFlush(engagement(EngagementStatus.CANCELED));
        engagementRepository.saveAndFlush(engagement(EngagementStatus.DRAFT));

        assertThat(engagementRepository.existsLive(maria.getId(), form1040.getId(), (short) 2025)).isTrue();
        assertThat(engagementRepository.count()).isEqualTo(2);
    }

    @Test
    void existsLive_ignoresCanceled() {
        engagementRepository.saveAndFlush(engagement(EngagementStatus.CANCELED));

        assertThat(engagementRepository.existsLive(maria.getId(), form1040.getId(), (short) 2025)).isFalse();
    }

    @Test
    void search_withNoFiltersAndWithEachFilter() {
        engagementRepository.saveAndFlush(engagement(EngagementStatus.IN_PREP));
        PageRequest page = PageRequest.of(0, 10);

        assertThat(engagementRepository.search(null, null, null, null, page)).hasSize(1);
        assertThat(engagementRepository.search(EngagementStatus.IN_PREP, maria.getId(), null, (short) 2025, page)).hasSize(1);
        assertThat(engagementRepository.search(EngagementStatus.FILED, null, null, null, page)).isEmpty();
        assertThat(engagementRepository.search(null, null, 999L, null, page)).isEmpty();
        assertThat(engagementRepository.search(null, null, null, (short) 2024, page)).isEmpty();
    }
}
