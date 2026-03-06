package com.workflow.customengine.repository;

import com.workflow.customengine.model.ServiceRegistry;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ServiceRegistryRepository extends JpaRepository<ServiceRegistry, String> {
    Optional<ServiceRegistry> findByServiceKeyAndActiveTrue(String serviceKey);
}
