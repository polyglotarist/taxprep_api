package com.taxprep.api.integration;

import com.taxprep.api.TestcontainersConfiguration;
import com.taxprep.api.config.JpaAuditingConfig;
import com.taxprep.api.entity.TaxService;
import com.taxprep.api.repository.TaxServiceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfiguration.class, JpaAuditingConfig.class})
class TaxServiceRepositoryIT {

    @Autowired TaxServiceRepository serviceRepository;

    @Test
    void flywaySeed_creates11Services() {
        assertThat(serviceRepository.count()).isEqualTo(11);
    }

    @Test
    void findByActive_returnsOnlyActiveServicesWithCategory() {
        Page<TaxService> page = serviceRepository.findByActive(true, PageRequest.of(0, 50));

        assertThat(page.getContent())
                .hasSize(11)
                .allMatch(TaxService::isActive)
                .allMatch(s -> s.getCategory().getCode() != null);
    }

    @Test
    void findByCode_findsForm1040() {
        assertThat(serviceRepository.findByCode("1040"))
                .hasValueSatisfying(s -> assertThat(s.getCategory().getCode()).isEqualTo("IND"));
    }
}
