package com.sanrats.employee.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Result of employee onboarding process.
 * Used by the employee.onboarding.workflow extension point.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OnboardingResult {
    
    /**
     * Whether onboarding completed successfully
     */
    @Builder.Default
    private boolean success = true;
    
    /**
     * The employee ID (may be auto-generated)
     */
    private Long employeeId;
    
    /**
     * Generated employee code (e.g., TECH-001, HC-002)
     */
    private String employeeCode;
    
    /**
     * Probation end date calculated from configuration
     */
    private LocalDate probationEndDate;
    
    /**
     * List of onboarding actions performed
     */
    @Builder.Default
    private List<OnboardingAction> actions = new ArrayList<>();
    
    /**
     * Any errors that occurred during onboarding
     */
    @Builder.Default
    private List<String> errors = new ArrayList<>();
    
    /**
     * Additional metadata from onboarding process
     */
    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();
    
    /**
     * Timestamp when onboarding was completed
     */
    @Builder.Default
    private LocalDateTime completedAt = LocalDateTime.now();
    
    /**
     * Create a successful onboarding result
     */
    public static OnboardingResult success(Long employeeId) {
        return OnboardingResult.builder()
                .success(true)
                .employeeId(employeeId)
                .build();
    }
    
    /**
     * Create a failed onboarding result
     */
    public static OnboardingResult failure(String error) {
        OnboardingResult result = new OnboardingResult();
        result.setSuccess(false);
        result.getErrors().add(error);
        return result;
    }
    
    /**
     * Add an action to the result
     */
    public OnboardingResult addAction(String name, String status, String description) {
        this.actions.add(new OnboardingAction(name, status, description, LocalDateTime.now()));
        return this;
    }
    
    /**
     * Add an error to the result
     */
    public OnboardingResult addError(String error) {
        this.success = false;
        this.errors.add(error);
        return this;
    }
    
    /**
     * Add metadata to the result
     */
    public OnboardingResult addMetadata(String key, Object value) {
        this.metadata.put(key, value);
        return this;
    }
    
    /**
     * Inner class for onboarding actions
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OnboardingAction {
        private String name;
        private String status; // COMPLETED, PENDING, FAILED, SKIPPED
        private String description;
        private LocalDateTime timestamp;
        
        public static OnboardingAction completed(String name, String description) {
            return new OnboardingAction(name, "COMPLETED", description, LocalDateTime.now());
        }
        
        public static OnboardingAction pending(String name, String description) {
            return new OnboardingAction(name, "PENDING", description, LocalDateTime.now());
        }
        
        public static OnboardingAction failed(String name, String description) {
            return new OnboardingAction(name, "FAILED", description, LocalDateTime.now());
        }
        
        public static OnboardingAction skipped(String name, String description) {
            return new OnboardingAction(name, "SKIPPED", description, LocalDateTime.now());
        }
    }
}
