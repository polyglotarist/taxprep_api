package com.taxprep.api.repository;

import com.taxprep.api.entity.AppUser;
import com.taxprep.api.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    List<AppUser> findByRoleInOrderByEmailAsc(Collection<Role> roles);
}