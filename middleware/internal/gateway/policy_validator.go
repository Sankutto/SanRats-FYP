package gateway

import (
	"context"
	"net/http"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/pkg/opa"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

// PolicyValidator validates requests against OPA policies
type PolicyValidator struct {
	opaEngine *opa.PolicyEngine
	db        *gorm.DB
	logger    *zap.Logger
}

// NewPolicyValidator creates a new policy validator
func NewPolicyValidator(opaEngine *opa.PolicyEngine, db *gorm.DB, logger *zap.Logger) *PolicyValidator {
	return &PolicyValidator{
		opaEngine: opaEngine,
		db:        db,
		logger:    logger,
	}
}

// ValidateRequest validates a request against policies
func (pv *PolicyValidator) ValidateRequest(c *gin.Context, tenantID string) error {
	// Extract request context
	headers := extractHeadersAsInterface(c)
	input := &opa.PolicyInput{
		TenantID: tenantID,
		Path:     c.Request.URL.Path,
		Method:   c.Request.Method,
		User: map[string]interface{}{
			"ip":         c.ClientIP(),
			"user_agent": c.Request.UserAgent(),
		},
		Metadata: map[string]interface{}{
			"headers": headers,
		},
	}

	// Evaluate policy
	result, err := pv.opaEngine.Evaluate(context.Background(), "tenant/access/allow", input)
	if err != nil {
		pv.logger.Error("Policy evaluation failed",
			zap.Error(err),
			zap.String("tenant_id", tenantID),
			zap.String("path", c.Request.URL.Path),
		)
		return pv.handlePolicyError(c, tenantID, "POLICY_EVALUATION_ERROR", err.Error())
	}

	// Check if request is allowed
	if !result.Allowed {
		return pv.handlePolicyViolation(c, tenantID, models.ViolationTypeAccess, result)
	}

	return nil
}

// handlePolicyViolation handles policy violation and returns error response
func (pv *PolicyValidator) handlePolicyViolation(c *gin.Context, tenantID string, violationType models.PolicyViolationType, policyResult *opa.PolicyResult) error {
	requestID := c.GetString("request_id")
	
	// Create violation record
	violation := &models.PolicyViolation{
		TenantID:        tenantID,
		RequestID:       requestID,
		ViolationType:   violationType,
		PolicyName:      "tenant_access_control",
		Endpoint:        c.Request.URL.Path,
		HTTPMethod:      c.Request.Method,
		ViolationReason: policyResult.Reason,
		PolicyDecision:  policyResult.Metadata,
		ClientIP:        c.ClientIP(),
		UserAgent:       c.Request.UserAgent(),
		RequestHeaders:  extractHeadersAsInterface(c),
		HTTPStatusCode:  http.StatusForbidden,
	}

	// Save violation to database (async)
	go pv.saveViolation(violation)

	// Determine HTTP status code based on violation type
	statusCode := getStatusCodeForViolation(violationType)
	
	// Create error response
	errorResp := models.NewErrorResponse(
		statusCode,
		string(violationType),
		getMessage(violationType, policyResult.Reason),
	).WithRequestID(requestID).WithDetails(map[string]interface{}{
		"policy":    "tenant_access_control",
		"tenant_id": tenantID,
	})

	c.JSON(statusCode, errorResp)
	c.Abort()
	
	return &PolicyViolationError{
		Type:    violationType,
		Message: policyResult.Reason,
	}
}

// handlePolicyError handles policy evaluation errors
func (pv *PolicyValidator) handlePolicyError(c *gin.Context, tenantID, code, message string) error {
	requestID := c.GetString("request_id")
	
	errorResp := models.NewErrorResponse(
		http.StatusInternalServerError,
		code,
		message,
	).WithRequestID(requestID)

	c.JSON(http.StatusInternalServerError, errorResp)
	c.Abort()
	
	return &PolicyViolationError{
		Type:    models.ViolationTypeCustom,
		Message: message,
	}
}

// saveViolation saves violation to database asynchronously
func (pv *PolicyValidator) saveViolation(violation *models.PolicyViolation) {
	if err := pv.db.Create(violation).Error; err != nil {
		pv.logger.Error("Failed to save policy violation",
			zap.Error(err),
			zap.String("tenant_id", violation.TenantID),
			zap.String("request_id", violation.RequestID),
		)
	}
}

// extractHeadersAsInterface extracts relevant headers from request as map[string]interface{}
func extractHeadersAsInterface(c *gin.Context) map[string]interface{} {
	headers := make(map[string]interface{})
	relevantHeaders := []string{
		"Authorization",
		"X-API-Key",
		"X-API-Version",
		"Accept-Version",
		"X-Customization-ID",
		"Content-Type",
		"Accept",
	}

	for _, key := range relevantHeaders {
		if value := c.GetHeader(key); value != "" {
			headers[key] = value
		}
	}

	return headers
}

// getStatusCodeForViolation returns HTTP status code for violation type
func getStatusCodeForViolation(violationType models.PolicyViolationType) int {
	switch violationType {
	case models.ViolationTypeAccess:
		return http.StatusForbidden
	case models.ViolationTypeRateLimit:
		return http.StatusTooManyRequests
	case models.ViolationTypeQuota:
		return http.StatusTooManyRequests
	case models.ViolationTypeInvalidInput:
		return http.StatusBadRequest
	case models.ViolationTypeBreaking:
		return http.StatusConflict
	case models.ViolationTypeVersion:
		return http.StatusConflict
	default:
		return http.StatusForbidden
	}
}

// getMessage returns user-friendly message for violation
func getMessage(violationType models.PolicyViolationType, reason string) string {
	if reason != "" {
		return reason
	}

	switch violationType {
	case models.ViolationTypeAccess:
		return "Access denied: You do not have permission to access this resource"
	case models.ViolationTypeRateLimit:
		return "Rate limit exceeded: Too many requests, please try again later"
	case models.ViolationTypeQuota:
		return "Quota exceeded: Your usage quota has been exhausted"
	case models.ViolationTypeInvalidInput:
		return "Invalid input: Request validation failed"
	case models.ViolationTypeBreaking:
		return "Breaking change detected: This operation would cause breaking changes"
	case models.ViolationTypeVersion:
		return "Version mismatch: API version incompatibility detected"
	default:
		return "Policy violation: Request does not comply with tenant policies"
	}
}

// PolicyViolationError represents a policy violation error
type PolicyViolationError struct {
	Type    models.PolicyViolationType
	Message string
}

func (e *PolicyViolationError) Error() string {
	return e.Message
}
