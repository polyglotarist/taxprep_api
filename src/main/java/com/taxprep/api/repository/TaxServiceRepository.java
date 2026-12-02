package com.taxprep.api.repository;

import com.taxprep.api.entity.TaxService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TaxServiceRepository extends JpaRepository<TaxService, Long> {

    boolean existsByCode(String code);

    @EntityGraph(attributePaths = "category")
    Optional<TaxService> findByCode(String code);

    @EntityGraph(attributePaths = "category")
    Page<TaxService> findByActive(boolean active, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "category")
    Page<TaxService> findAll(Pageable pageable);
}
