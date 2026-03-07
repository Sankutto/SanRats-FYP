package com.workflow.customengine.service;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class RatsAuthClient {

    private final RestTemplate restTemplate;

    @Value("${rats.auth.base-url}")
    private String ratsAuthBaseUrl;

    public ValidationResult validateToken(String token) {
        String url = ratsAuthBaseUrl + "/api/v1/auth/validate";
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Bearer " + token);
            HttpEntity<Void> entity = new HttpEntity<>(headers);

            ResponseEntity<Map> response = restTemplate.exchange(
                url, HttpMethod.POST, entity, Map.class
            );

            Map body = response.getBody();
            if (body == null || !Boolean.TRUE.equals(body.get("success"))) {
                return ValidationResult.invalid("RATS validation failed");
            }

            Object dataObj = body.get("data");
            if (!(dataObj instanceof Map)) {
                return ValidationResult.invalid("Invalid validation payload");
            }

            Map data = (Map) dataObj;
            Boolean valid = (Boolean) data.get("valid");
            if (valid == null || !valid) {
                return ValidationResult.invalid((String) data.getOrDefault("reason", "Invalid token"));
            }

            return new ValidationResult(
                true,
                (String) data.get("tenantId"),
                (String) data.get("role"),
                (String) data.get("userId"),
                (String) data.get("reason")
            );
        } catch (RestClientException e) {
            log.error("RATS token validation error: {}", e.getMessage(), e);
            return ValidationResult.invalid("RATS validation error");
        }
    }

    @Data
    @AllArgsConstructor
    public static class ValidationResult {
        private boolean valid;
        private String tenantId;
        private String role;
        private String userId;
        private String reason;

        public static ValidationResult invalid(String reason) {
            return new ValidationResult(false, null, null, null, reason);
        }
    }
}
