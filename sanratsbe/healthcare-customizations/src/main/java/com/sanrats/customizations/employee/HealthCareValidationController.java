package com.sanrats.customizations.employee;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * HealthCare Inc Employee Validation Customization.
 * 
 * Extension Point: employee.validation.rules (BEFORE mode)
 * 
 * HealthCare-specific validation rules:
 * - HIPAA training acknowledgment required
 * - Medical license verification for clinical roles
 * - Background check status
 * - Emergency contact required
 */
@RestController
@RequestMapping("/api/customizations/employee/validation")
@Slf4j
public class HealthCareValidationController {

    private static final Set<String> CLINICAL_DEPARTMENTS = Set.of(
            "Nursing", "Physicians", "Surgery", "Emergency", "ICU", "Pediatrics", "Radiology"
    );

    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> validateEmployee(@RequestBody Map<String, Object> request) {
        log.info("HealthCare validation customization invoked");

        Map<String, Object> payload = extractPayload(request);
        Map<String, Object> result = new HashMap<>();
        List<Map<String, String>> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Map<String, Object> metadata = new HashMap<>();

        String department = (String) payload.get("department");
        @SuppressWarnings("unchecked")
        Map<String, Object> payloadMetadata = (Map<String, Object>) payload.get("metadata");
        if (payloadMetadata == null) {
            payloadMetadata = new HashMap<>();
        }

        // Rule 1: HIPAA Training Acknowledgment
        Boolean hipaaAcknowledged = (Boolean) payloadMetadata.get("hipaaTrainingAcknowledged");
        if (hipaaAcknowledged == null || !hipaaAcknowledged) {
            errors.add(Map.of(
                    "field", "metadata.hipaaTrainingAcknowledged",
                    "message", "HIPAA training acknowledgment is required for all HealthCare Inc employees"
            ));
        }

        // Rule 2: Medical License for Clinical Roles
        if (department != null && CLINICAL_DEPARTMENTS.contains(department)) {
            String licenseNumber = (String) payloadMetadata.get("medicalLicenseNumber");
            String licenseState = (String) payloadMetadata.get("licenseState");
            
            if (licenseNumber == null || licenseNumber.trim().isEmpty()) {
                errors.add(Map.of(
                        "field", "metadata.medicalLicenseNumber",
                        "message", "Medical license number is required for clinical department staff"
                ));
            }
            if (licenseState == null || licenseState.trim().isEmpty()) {
                errors.add(Map.of(
                        "field", "metadata.licenseState",
                        "message", "License issuing state is required for clinical staff"
                ));
            } else {
                // Simulate license verification
                boolean licenseValid = simulateLicenseVerification(licenseNumber, licenseState);
                if (!licenseValid) {
                    errors.add(Map.of(
                            "field", "metadata.medicalLicenseNumber",
                            "message", "Medical license could not be verified with state board"
                    ));
                }
            }
        }

        // Rule 3: Background Check Status
        String backgroundCheckStatus = (String) payloadMetadata.get("backgroundCheckStatus");
        if (backgroundCheckStatus == null || !"CLEARED".equals(backgroundCheckStatus)) {
            if ("PENDING".equals(backgroundCheckStatus)) {
                warnings.add("Background check is pending - employee can start but access will be limited");
            } else {
                errors.add(Map.of(
                        "field", "metadata.backgroundCheckStatus",
                        "message", "Background check must be initiated before hiring"
                ));
            }
        }

        // Rule 4: Emergency Contact Required
        String emergencyContact = (String) payloadMetadata.get("emergencyContactName");
        String emergencyPhone = (String) payloadMetadata.get("emergencyContactPhone");
        if (emergencyContact == null || emergencyPhone == null) {
            errors.add(Map.of(
                    "field", "metadata.emergencyContact",
                    "message", "Emergency contact information is required"
            ));
        }

        // Enrich metadata
        payloadMetadata.put("healthCareValidated", true);
        payloadMetadata.put("validatedBy", "HealthCareComplianceService");
        payloadMetadata.put("complianceCheckDate", LocalDateTime.now().toString());
        payload.put("metadata", payloadMetadata);

        // Build result
        boolean isValid = errors.isEmpty();
        result.put("valid", isValid);
        result.put("errors", errors);
        result.put("warnings", warnings);
        result.put("validatedRequest", payload);

        metadata.put("validatedAt", LocalDateTime.now().toString());
        metadata.put("tenantId", "tenant_002");
        metadata.put("validationType", "HEALTHCARE_HIPAA_COMPLIANT");
        metadata.put("requiresClinicalCredentials", CLINICAL_DEPARTMENTS.contains(department));
        result.put("metadata", metadata);

        log.info("HealthCare validation result: valid={}, errors={}", isValid, errors.size());

        return ResponseEntity.ok(Map.of(
                "success", true,
                "result", result
        ));
    }

    private Map<String, Object> extractPayload(Map<String, Object> request) {
        @SuppressWarnings("unchecked")
        List<Object> args = (List<Object>) request.get("arguments");
        if (args != null && !args.isEmpty()) {
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = (Map<String, Object>) args.get(0);
            return new HashMap<>(payload);
        }
        return new HashMap<>();
    }

    private boolean simulateLicenseVerification(String licenseNumber, String state) {
        // Simulate checking against state medical board
        log.info("Simulating license verification: {} in {}", licenseNumber, state);
        return licenseNumber != null && licenseNumber.length() >= 6;
    }
}
