package com.ebookstore.auth.repository;

import com.ebookstore.auth.constant.RoleName;
import com.ebookstore.auth.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoleRepository
        extends JpaRepository<Role, Long> {

    Optional<Role> findByName(RoleName name);
}