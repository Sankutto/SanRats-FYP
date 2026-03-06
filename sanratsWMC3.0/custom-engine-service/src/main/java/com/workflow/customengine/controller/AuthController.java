package com.workflow.customengine.controller;

import com.workflow.customengine.dto.LoginRequest;
import com.workflow.customengine.dto.LoginResponse;
import com.workflow.customengine.model.User;
import com.workflow.customengine.repository.UserRepository;
import com.workflow.customengine.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest request) {
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new RuntimeException("Invalid credentials"));
        
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new RuntimeException("Invalid credentials");
        }
        
        if (!user.getActive()) {
            throw new RuntimeException("User account is disabled");
        }
        
        String token = jwtUtil.generateToken(user.getUsername(), user.getTenantId(), user.getRole().name());
        
        log.info("✅ User logged in: {} (tenant: {})", user.getUsername(), user.getTenantId());
        
        return ResponseEntity.ok(LoginResponse.builder()
                .token(token)
                .username(user.getUsername())
                .tenantId(user.getTenantId())
                .role(user.getRole().name())
                .build());
    }
}
