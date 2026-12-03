package com.taxprep.api.repository;

import com.taxprep.api.entity.Client;
import com.taxprep.api.enums.ClientType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ClientRepository extends JpaRepository<Client, Long> {

    boolean existsByEmailIgnoreCase(String email);

    /** The client whose enabled portal login has this email (the signed-in client). */
    Optional<Client> findByPortalUserEmailAndPortalUserEnabledTrue(String email);

    /**
     * Matches first name, last name, business name or email; type is optional.
     * An empty query means "any": never pass null, PostgreSQL can't type a null text parameter (lower(bytea)).
     */
    @Query("""
        select c from Client c
        where (:type is null or c.clientType = :type)
          and (:q = ''
               or lower(c.lastName) like lower(concat('%', :q, '%'))
               or lower(c.firstName) like lower(concat('%', :q, '%'))
               or lower(coalesce(c.businessName, '')) like lower(concat('%', :q, '%'))
               or lower(c.email) like lower(concat('%', :q, '%')))
        """)
    Page<Client> search(@Param("q") String query, @Param("type") ClientType type, Pageable pageable);
}
