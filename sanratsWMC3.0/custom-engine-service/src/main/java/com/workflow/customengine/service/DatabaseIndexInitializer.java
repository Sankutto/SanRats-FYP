package com.workflow.customengine.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DatabaseIndexInitializer implements CommandLineRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(String... args) {
        createPolicyIndexes();
    }

    private void createPolicyIndexes() {
        // Query pattern: tenant_id + process_key + activity_id + injection_point + active
        jdbcTemplate.execute("""
            CREATE INDEX IF NOT EXISTS idx_injection_policy_lookup
            ON injection_policies (tenant_id, process_key, activity_id, injection_point, active)
            """);

        // Query pattern: tenant_id + process_key + active
        jdbcTemplate.execute("""
            CREATE INDEX IF NOT EXISTS idx_injection_policy_tenant_process_active
            ON injection_policies (tenant_id, process_key, active)
            """);

        log.info("Ensured policy lookup indexes exist");
    }
}
