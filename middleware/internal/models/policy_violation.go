package models

import (
	"fmt"
	"time"

	"gorm.io/gorm"
)

// PolicyViolationType represents the type of policy violation
type PolicyViolationType string

const (
	ViolationTypeAccess       PolicyViolationType = "ACCESS_DENIED"
	ViolationTypeRateLimit    PolicyViolationType = "RATE_LIMIT_EXCEEDED"
	ViolationTypeQuota        PolicyViolationType = "QUOTA_EXCEEDED"
	ViolationTypeInvalidInput PolicyViolationType = "INVALID_INPUT"
	ViolationTypeBreaking     PolicyViolationType = "BREAKING_CHANGE"
	ViolationTypeVersion      PolicyViolationType = "VERSION_MISMATCH"
	ViolationTypeCustom       PolicyViolationType = "CUSTOM_POLICY"
)

// PolicyViolation represents a policy violation event
type PolicyViolation struct {
	ID              uint                   `gorm:"primaryKey" json:"id"`
	TenantID        string                 `gorm:"type:varchar(255);not null;index" json:"tenant_id"`
	RequestID       string                 `gorm:"type:varchar(255);index" json:"request_id"`
	ViolationType   PolicyViolationType    `gorm:"type:varchar(50);not null" json:"violation_type"`
	PolicyName      string                 `gorm:"type:varchar(255)" json:"policy_name"`
	Endpoint        string                 `gorm:"type:varchar(500);not null" json:"endpoint"`
	HTTPMethod      string                 `gorm:"type:varchar(10);not null" json:"http_method"`
	ViolationReason string                 `gorm:"type:text;not null" json:"violation_reason"`
	PolicyDecision  map[string]interface{} `gorm:"type:jsonb" json:"policy_decision"`
	ClientIP        string                 `gorm:"type:varchar(50)" json:"client_ip"`
	UserAgent       string                 `gorm:"type:varchar(500)" json:"user_agent"`
	RequestHeaders  map[string]interface{} `gorm:"type:jsonb" json:"request_headers"`
	HTTPStatusCode  int                    `gorm:"not null" json:"http_status_code"`
	CreatedAt       time.Time              `json:"created_at"`
	UpdatedAt       time.Time              `json:"updated_at"`
	DeletedAt       gorm.DeletedAt         `gorm:"index" json:"-"`
}

// TableName sets the table name for GORM
func (PolicyViolation) TableName() string {
	return "policy_violations"
}

// ValidationError represents a configuration validation error
type ValidationError struct {
	Field   string `json:"field"`
	Message string `json:"message"`
	Value   string `json:"value,omitempty"`
}

// Error implements the error interface
func (v *ValidationError) Error() string {
	if v.Value != "" {
		return fmt.Sprintf("%s: %s (value: %s)", v.Field, v.Message, v.Value)
	}
	return fmt.Sprintf("%s: %s", v.Field, v.Message)
}

// ErrorResponse represents a structured error response for the frontend
type ErrorResponse struct {
	Error            string                 `json:"error"`
	Message          string                 `json:"message"`
	Code             string                 `json:"code"`
	HTTPStatusCode   int                    `json:"status_code"`
	RequestID        string                 `json:"request_id,omitempty"`
	Timestamp        time.Time              `json:"timestamp"`
	ValidationErrors []ValidationError      `json:"validation_errors,omitempty"`
	Details          map[string]interface{} `json:"details,omitempty"`
}

// NewErrorResponse creates a new error response
func NewErrorResponse(statusCode int, code, message string) *ErrorResponse {
	return &ErrorResponse{
		Error:          getErrorName(statusCode),
		Message:        message,
		Code:           code,
		HTTPStatusCode: statusCode,
		Timestamp:      time.Now(),
	}
}

// WithRequestID adds request ID to error response
func (e *ErrorResponse) WithRequestID(requestID string) *ErrorResponse {
	e.RequestID = requestID
	return e
}

// WithValidationErrors adds validation errors
func (e *ErrorResponse) WithValidationErrors(errors []ValidationError) *ErrorResponse {
	e.ValidationErrors = errors
	return e
}

// WithDetails adds additional details
func (e *ErrorResponse) WithDetails(details map[string]interface{}) *ErrorResponse {
	e.Details = details
	return e
}

// getErrorName returns a human-readable error name based on status code
func getErrorName(statusCode int) string {
	switch statusCode {
	case 400:
		return "Bad Request"
	case 401:
		return "Unauthorized"
	case 403:
		return "Forbidden"
	case 404:
		return "Not Found"
	case 409:
		return "Conflict"
	case 422:
		return "Unprocessable Entity"
	case 429:
		return "Too Many Requests"
	case 500:
		return "Internal Server Error"
	case 502:
		return "Bad Gateway"
	case 503:
		return "Service Unavailable"
	case 504:
		return "Gateway Timeout"
	default:
		return "Error"
	}
}
