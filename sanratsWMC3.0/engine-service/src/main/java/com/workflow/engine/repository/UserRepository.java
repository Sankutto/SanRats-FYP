package com.workflow.engine.repository;

import com.workflow.engine.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    Optional<User> findByEmail(String email);
    List<User> findByTenantId(String tenantId);
    boolean existsByUsername(String username);
    boolean existsByEmail(String email);
}
