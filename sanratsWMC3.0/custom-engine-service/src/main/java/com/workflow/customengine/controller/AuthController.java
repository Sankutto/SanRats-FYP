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
        throw new RuntimeException("WMC login disabled. Use RATS /api/v1/auth/login.");
    }
}
