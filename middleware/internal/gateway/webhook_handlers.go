package gateway

import (
	"net/http"
	"time"

	"sanrats-middleware/internal/registry"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
)

// WebhookHandler handles CI/CD webhook requests
type WebhookHandler struct {
	detector *registry.BreakingChangeDetector
	logger   *zap.Logger
}

// NewWebhookHandler creates a new webhook handler
func NewWebhookHandler(detector *registry.BreakingChangeDetector, logger *zap.Logger) *WebhookHandler {
	return &WebhookHandler{
		detector: detector,
		logger:   logger,
	}
}

// SchemaValidationRequest represents the webhook request for schema validation
type SchemaValidationRequest struct {
	Service         string                 `json:"service" binding:"required"`
	NewVersion      string                 `json:"new_version" binding:"required"`
	PreviousVersion string                 `json:"previous_version" binding:"required"`
	OpenAPISpec     map[string]interface{} `json:"openapi_spec" binding:"required"`
	DeploymentID    string                 `json:"deployment_id" binding:"required"`
	TriggeredBy     string                 `json:"triggered_by"`
}

// SchemaValidationResponse represents the webhook response
type SchemaValidationResponse struct {
	Approved                   bool                        `json:"approved"`
	DeploymentID               string                      `json:"deployment_id"`
	Reason                     string                      `json:"reason,omitempty"`
	Changes                    []registry.SchemaChange     `json:"changes"`
	CompatibilityMatrixUpdated bool                        `json:"compatibility_matrix_updated,omitempty"`
	CompatibleAPIVersions      []string                    `json:"compatible_api_versions,omitempty"`
	Recommendations            []string                    `json:"recommendations,omitempty"`
}

// ValidateSchema handles POST /webhooks/schema-validation
func (h *WebhookHandler) ValidateSchema(c *gin.Context) {
	var req SchemaValidationRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":      "invalid_request",
			"message":    "Invalid request body",
			"details":    err.Error(),
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	// Get the previous schema version from registry
	ctx := c.Request.Context()
	oldSchema, err := h.detector.GetRegistry().GetSchema(ctx, req.Service, req.PreviousVersion)
	if err != nil {
		h.logger.Warn("Previous version not found, treating as initial version",
			zap.String("service", req.Service),
			zap.String("version", req.PreviousVersion))
		
		// If no previous version exists, approve as new service
		c.JSON(http.StatusOK, SchemaValidationResponse{
			Approved:                   true,
			DeploymentID:               req.DeploymentID,
			Changes:                    []registry.SchemaChange{},
			CompatibilityMatrixUpdated: true,
			CompatibleAPIVersions:      []string{req.NewVersion},
			Recommendations:            []string{"Initial schema version - no breaking changes"},
		})
		return
	}

	// Detect changes between old and new schema
	changes, err := h.detector.DetectChanges(ctx, oldSchema.OpenAPISpec, req.OpenAPISpec)
	if err != nil {
		h.logger.Error("Failed to detect schema changes", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":      "internal_error",
			"message":    "Failed to analyze schema changes",
			"request_id": c.GetString("request_id"),
			"timestamp":  time.Now(),
		})
		return
	}

	// Check if there are breaking changes
	hasBreaking := h.detector.HasBreakingChanges(changes)
	
	if hasBreaking {
		// Deployment REJECTED due to breaking changes
		recommendations := h.detector.GenerateRecommendations(changes, req.PreviousVersion)
		
		c.JSON(http.StatusOK, SchemaValidationResponse{
			Approved:        false,
			DeploymentID:    req.DeploymentID,
			Reason:          "breaking_changes_detected",
			Changes:         changes,
			Recommendations: recommendations,
		})
		
		h.logger.Warn("Deployment rejected due to breaking changes",
			zap.String("service", req.Service),
			zap.String("deployment_id", req.DeploymentID),
			zap.Int("breaking_changes", countBreakingChanges(changes)))
		return
	}

	// Deployment APPROVED - no breaking changes
	compatibleVersions := extractCompatibleVersions(req.NewVersion)
	
	c.JSON(http.StatusOK, SchemaValidationResponse{
		Approved:                   true,
		DeploymentID:               req.DeploymentID,
		Changes:                    changes,
		CompatibilityMatrixUpdated: true,
		CompatibleAPIVersions:      compatibleVersions,
	})
	
	h.logger.Info("Deployment approved",
		zap.String("service", req.Service),
		zap.String("deployment_id", req.DeploymentID),
		zap.Int("non_breaking_changes", len(changes)))
}

// countBreakingChanges counts the number of breaking changes
func countBreakingChanges(changes []registry.SchemaChange) int {
	count := 0
	for _, change := range changes {
		if change.Type == registry.ChangeTypeBreaking {
			count++
		}
	}
	return count
}

// extractCompatibleVersions extracts compatible API versions from a version string
func extractCompatibleVersions(version string) []string {
	// Simple implementation - can be enhanced with proper semver parsing
	// For version "2.0.0", return ["v2", "v2.0", "v2.0.0"]
	versions := []string{
		"v" + version,
	}
	return versions
}
