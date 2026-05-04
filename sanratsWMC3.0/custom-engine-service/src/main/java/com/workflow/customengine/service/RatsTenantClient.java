package com.workflow.customengine.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class RatsTenantClient {

    private final RestTemplate restTemplate;

    @Value("${rats.middleware.base-url}")
    private String ratsBaseUrl;

    @Value("${rats.auth.base-url}")
    private String ratsAuthBaseUrl;

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> listTenants() {
        // Call tabepm-service directly — returns ApiResponse<List<TenantDTO>>
        String url = ratsAuthBaseUrl + "/api/v1/tenants?activeOnly=true";
        try {
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {}
            );
            Map<String, Object> body = response.getBody();
            if (body == null || body.get("data") == null) {
                return List.of();
            }
            return (List<Map<String, Object>>) body.get("data");
        } catch (RestClientException e) {
            log.error("Failed to list tenants from tabepm-service: {}", e.getMessage(), e);
            throw e;
        }
    }

    public Map<String, Object> getTenant(String tenantId) {
        String url = ratsBaseUrl + "/admin/tenants/" + tenantId;
        try {
            return restTemplate.getForObject(url, Map.class);
        } catch (RestClientException e) {
            log.error("Failed to get tenant {} from RATS: {}", tenantId, e.getMessage(), e);
            throw e;
        }
    }

    public Map<String, Object> createTenant(Map<String, Object> payload) {
        String url = ratsBaseUrl + "/admin/tenants";
        try {
            return restTemplate.postForObject(url, payload, Map.class);
        } catch (RestClientException e) {
            log.error("Failed to create tenant in RATS: {}", e.getMessage(), e);
            throw e;
        }
    }
}
