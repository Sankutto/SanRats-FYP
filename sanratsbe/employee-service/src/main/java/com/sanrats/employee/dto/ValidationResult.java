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
    
    /**
     * Whether validation passed
     */
    @Builder.Default
    private boolean valid = true;
    
    /**
     * List of validation errors
     */
    @Builder.Default
    private List<ValidationError> errors = new ArrayList<>();
    
    /**
     * List of validation warnings (non-blocking)
     */
    @Builder.Default
    private List<String> warnings = new ArrayList<>();
    
    /**
     * Additional metadata from validation process
     */
    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();
    
    /**
     * The validated/transformed request (may be modified by validation)
     */
    private CreateEmployeeRequest validatedRequest;
    
    /**
     * Create a successful validation result
     */
    public static ValidationResult success(CreateEmployeeRequest request) {
        return ValidationResult.builder()
                .valid(true)
                .validatedRequest(request)
                .build();
    }
    
    /**
     * Create a failed validation result with a single error
     */
    public static ValidationResult failure(String field, String message) {
        ValidationResult result = new ValidationResult();
        result.setValid(false);
        result.getErrors().add(new ValidationError(field, message));
        return result;
    }
    
    /**
     * Create a failed validation result with multiple errors
     */
    public static ValidationResult failure(List<ValidationError> errors) {
        ValidationResult result = new ValidationResult();
        result.setValid(false);
        result.setErrors(errors);
        return result;
    }
    
    /**
     * Add an error to the result
     */
    public ValidationResult addError(String field, String message) {
        this.valid = false;
        this.errors.add(new ValidationError(field, message));
        return this;
    }
    
    /**
     * Add a warning to the result
     */
    public ValidationResult addWarning(String message) {
        this.warnings.add(message);
        return this;
    }
    
    /**
     * Add metadata to the result
     */
    public ValidationResult addMetadata(String key, Object value) {
        this.metadata.put(key, value);
        return this;
    }
    
    /**
     * Check if there are any errors
     */
    public boolean hasErrors() {
        return !this.errors.isEmpty();
    }
    
    /**
     * Check if there are any warnings
     */
    public boolean hasWarnings() {
        return !this.warnings.isEmpty();
    }
    
    /**
     * Inner class for validation errors
     */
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
