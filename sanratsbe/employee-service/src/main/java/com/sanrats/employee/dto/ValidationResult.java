package com.sanrats.employee.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Result of employee validation.
 * Used by the employee.validation.rules extension point.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidationResult {

    @Builder.Default
    private boolean valid = true;

    @Builder.Default
    private List<ValidationError> errors = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();

    private CreateEmployeeRequest validatedRequest;

    public static ValidationResult success(CreateEmployeeRequest request) {
        return ValidationResult.builder()
                .valid(true)
                .validatedRequest(request)
                .build();
    }

    public static ValidationResult failure(String field, String message) {
        ValidationResult result = new ValidationResult();
        result.setValid(false);
        result.getErrors().add(new ValidationError(field, message));
        return result;
    }

    public static ValidationResult failure(List<ValidationError> errors) {
        ValidationResult result = new ValidationResult();
        result.setValid(false);
        result.setErrors(errors);
        return result;
    }

    public ValidationResult addError(String field, String message) {
        this.valid = false;
        this.errors.add(new ValidationError(field, message));
        return this;
    }

    public ValidationResult addWarning(String message) {
        this.warnings.add(message);
        return this;
    }

    public ValidationResult addMetadata(String key, Object value) {
        this.metadata.put(key, value);
        return this;
    }

    public boolean hasErrors() {
        return !this.errors.isEmpty();
    }

    public boolean hasWarnings() {
        return !this.warnings.isEmpty();
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ValidationError {
        private String field;
        private String message;

        @Override
        public String toString() {
            return field + ": " + message;
        }
    }
}