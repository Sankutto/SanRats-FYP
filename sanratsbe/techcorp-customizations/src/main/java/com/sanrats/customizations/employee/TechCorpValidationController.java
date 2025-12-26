package com.sanrats.customizations.employee;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

/**
 * TechCorp Employee Validation Customization.
 * 
 * Extension Point: employee.validation.rules (BEFORE mode)
 * 
 * TechCorp-specific validation rules:
 * - Requires GitHub username in metadata
 * - Email must be @techcorp.com domain
 * - Department must be from allowed list
 * - Validates against internal employee directory (simulated)
 */
@RestController
@RequestMapping("/api/customizations/employee/validation")
@Slf4j
public class TechCorpValidationController {

    private static final Pattern GITHUB_PATTERN = Pattern.compile("^[a-zA-Z0-9](?:[a-zA-Z0-9-]*[a-zA-Z0-9])?$");
    private static final Set<String> ALLOWED_DEPARTMENTS = Set.of(
            "Engineering", "Product", "Design", "DevOps", "QA", "Security", "Data Science");

    /**
     * Validate employee request with TechCorp-specific rules.
     * Called by TABEPM SDK when employee.validation.rules extension point is
     * triggered.
     */
    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> validateEmployee(@RequestBody Map<String, Object> request) {
        log.info("TechCorp validation customization invoked");

        Map<String, Object> payload = extractPayload(request);
        Map<String, Object> result = new HashMap<>();
        List<Map<String, String>> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Map<String, Object> metadata = new HashMap<>();

        String email = (String) payload.get("email");
        String fullName = (String) payload.get("fullName");
        String department = (String) payload.get("department");
        @SuppressWarnings("unchecked")
        Map<String, Object> payloadMetadata = (Map<String, Object>) payload.get("metadata");

        // Rule 1: Email must be @techcorp.com
        if (email != null && !email.toLowerCase().endsWith("@techcorp.com")) {
            errors.add(Map.of(
                    "field", "email",
                    "message", "TechCorp employees must use @techcorp.com email domain"));
        }

        // Rule 2: GitHub username required
        String githubUsername = null;
        if (payloadMetadata != null) {
            githubUsername = (String) payloadMetadata.get("githubUsername");
        }
        if (githubUsername == null || githubUsername.trim().isEmpty()) {
            errors.add(Map.of(
                    "field", "metadata.githubUsername",
                    "message", "GitHub username is required for TechCorp employees"));
        } else if (!GITHUB_PATTERN.matcher(githubUsername).matches()) {
            errors.add(Map.of(
                    "field", "metadata.githubUsername",
                    "message", "Invalid GitHub username format"));
        }

        // Rule 3: Department must be from allowed list
        if (department != null && !ALLOWED_DEPARTMENTS.contains(department)) {
            errors.add(Map.of(
                    "field", "department",
                    "message", "Department must be one of: " + String.join(", ", ALLOWED_DEPARTMENTS)));
        }

        // Rule 4: Check for duplicate (simulated)
        if (email != null && simulateEmployeeDirectoryCheck(email)) {
            errors.add(Map.of(
                    "field", "email",
                    "message", "Employee with this email already exists in TechCorp directory"));
        }

        // Add enriched metadata
        if (payloadMetadata == null) {
            payloadMetadata = new HashMap<>();
        }
        payloadMetadata.put("techCorpValidated", true);
        payloadMetadata.put("validatedBy", "TechCorpValidationService");
        payload.put("metadata", payloadMetadata);

        // Warnings
        if (department != null && "Security".equals(department)) {
            warnings.add("Security department requires additional background check - HR will follow up");
        }

        // Build result
        boolean isValid = errors.isEmpty();
        result.put("valid", isValid);
        result.put("errors", errors);
        result.put("warnings", warnings);
        result.put("validatedRequest", payload);

        metadata.put("validatedAt", LocalDateTime.now().toString());
        metadata.put("tenantId", "tenant_001");
        metadata.put("validationType", "TECHCORP_CUSTOM");
        metadata.put("customizationVersion", "1.0.0");
        result.put("metadata", metadata);

        log.info("TechCorp validation result: valid={}, errors={}", isValid, errors.size());

        return ResponseEntity.ok(Map.of(
                "success", true,
                "result", result));
    }

    private Map<String, Object> extractPayload(Map<String, Object> request) {
        // The SDK sends the original method arguments
        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");
        if (args != null && !args.isEmpty()) {
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = (Map<String, Object>) args.get(0);
            return new HashMap<>(payload);
        }
        return new HashMap<>();
    }

    private boolean simulateEmployeeDirectoryCheck(String email) {
        // Simulate checking against existing directory
        Set<String> existingEmails = Set.of(
                "ceo@techcorp.com",
                "cto@techcorp.com");
        return existingEmails.contains(email.toLowerCase());
    }
}
