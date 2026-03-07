package com.workflow.customengine.config;

import com.workflow.customengine.model.User;
import com.workflow.customengine.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {
    
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    
    @Override
    public void run(String... args) {
        // Auth is now handled by RATS/TABEPM.
        // WMC no longer seeds local users to avoid tenant/auth conflicts.
        log.info("WMC user seeding disabled (RATS auth is source-of-truth)");
    }
}
