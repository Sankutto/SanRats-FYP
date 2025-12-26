package com.sanrats.customizations.employee;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * ManufacturingCo Employee Validation Customization.
 * 
 * Extension Point: employee.validation.rules (BEFORE mode)
 * 
 * Manufacturing-specific validation rules:
 * - Shift assignment required
 * - Safety certification check
 * - Equipment training verification
 * - Union membership status
 */
@RestController
@RequestMapping("/api/customizations/employee/validation")
@Slf4j
public class ManufacturingValidationController {

    private static final Set<String> VALID_SHIFTS = Set.of("DAY", "SWING", "NIGHT", "ROTATING");
    private static final Set<String> FLOOR_DEPARTMENTS = Set.of(
            "Assembly", "Welding", "Quality Control", "Packaging", "Maintenance", "Logistics"
    );

    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> validateEmployee(@RequestBody Map<String, Object> request) {
        log.info("ManufacturingCo validation customization invoked");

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

        boolean isFloorWorker = department != null && FLOOR_DEPARTMENTS.contains(department);

        // Rule 1: Shift Assignment Required
        String shift = (String) payloadMetadata.get("shiftAssignment");
        if (shift == null || shift.trim().isEmpty()) {
            errors.add(Map.of(
                    "field", "metadata.shiftAssignment",
                    "message", "Shift assignment is required (DAY, SWING, NIGHT, or ROTATING)"
            ));
        } else if (!VALID_SHIFTS.contains(shift.toUpperCase())) {
            errors.add(Map.of(
                    "field", "metadata.shiftAssignment",
                    "message", "Invalid shift. Must be one of: " + String.join(", ", VALID_SHIFTS)
            ));
        }

        // Rule 2: Safety Certification for Floor Workers
        if (isFloorWorker) {
            Boolean safetyCertified = (Boolean) payloadMetadata.get("safetyCertified");
            String certificationDate = (String) payloadMetadata.get("safetyCertificationDate");

            if (safetyCertified == null || !safetyCertified) {
                errors.add(Map.of(
                        "field", "metadata.safetyCertified",
                        "message", "Safety certification is required for floor workers"
                ));
            }
            if (certificationDate == null) {
                warnings.add("Safety certification date not provided - will need to be verified by Safety Officer");
            }

            // Equipment Training Check
            @SuppressWarnings("unchecked")
            List<String> trainedEquipment = (List<String>) payloadMetadata.get("equipmentTraining");
            if (trainedEquipment == null || trainedEquipment.isEmpty()) {
                warnings.add("No equipment training records found - training will be scheduled during onboarding");
            }
        }

        // Rule 3: Union Membership Status
        String unionStatus = (String) payloadMetadata.get("unionMembershipStatus");
        if (unionStatus == null) {
            // Default to non-union pending
            payloadMetadata.put("unionMembershipStatus", "PENDING_REVIEW");
            warnings.add("Union membership status will be reviewed by HR");
        }

        // Rule 4: Emergency Contact Required (safety requirement)
        String emergencyContact = (String) payloadMetadata.get("emergencyContactName");
        if (emergencyContact == null || emergencyContact.trim().isEmpty()) {
            errors.add(Map.of(
                    "field", "metadata.emergencyContactName",
                    "message", "Emergency contact is required for all manufacturing employees"
            ));
        }

        // Enrich metadata
        payloadMetadata.put("manufacturingValidated", true);
        payloadMetadata.put("validatedBy", "ManufacturingComplianceService");
        payloadMetadata.put("isFloorWorker", isFloorWorker);
        payload.put("metadata", payloadMetadata);

        // Build result
        boolean isValid = errors.isEmpty();
        result.put("valid", isValid);
        result.put("errors", errors);
        result.put("warnings", warnings);
        result.put("validatedRequest", payload);

        metadata.put("validatedAt", LocalDateTime.now().toString());
        metadata.put("tenantId", "tenant_003");
        metadata.put("validationType", "MANUFACTURING_SAFETY_COMPLIANT");
        metadata.put("requiresSafetyTraining", isFloorWorker);
        result.put("metadata", metadata);

        log.info("ManufacturingCo validation result: valid={}, errors={}", isValid, errors.size());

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
}
