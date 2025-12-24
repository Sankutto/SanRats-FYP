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

    @Builder.Default
    private boolean success = true;

    private Long employeeId;
    private String employeeCode;
    private LocalDate probationEndDate;

    @Builder.Default
    private List<OnboardingAction> actions = new ArrayList<>();

    @Builder.Default
    private List<String> errors = new ArrayList<>();

    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();

    @Builder.Default
    private LocalDateTime completedAt = LocalDateTime.now();

    public static OnboardingResult success(Long employeeId) {
        return OnboardingResult.builder()
                .success(true)
                .employeeId(employeeId)
                .build();
    }

    public static OnboardingResult failure(String error) {
        OnboardingResult result = new OnboardingResult();
        result.setSuccess(false);
        result.getErrors().add(error);
        return result;
    }

    public OnboardingResult addAction(String name, String status, String description) {
        this.actions.add(new OnboardingAction(name, status, description, LocalDateTime.now()));
        return this;
    }

    public OnboardingResult addError(String error) {
        this.success = false;
        this.errors.add(error);
        return this;
    }

    public OnboardingResult addMetadata(String key, Object value) {
        this.metadata.put(key, value);
        return this;
    }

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