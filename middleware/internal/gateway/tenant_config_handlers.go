package gateway

import (
	"encoding/json"
	"net/http"
	"time"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/internal/tabepm"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

type TenantConfigHandler struct {
	db           *gorm.DB
	logger       *zap.Logger
	tabepmClient *tabepm.Client
}

func NewTenantConfigHandler(db *gorm.DB, logger *zap.Logger, tabepmClient *tabepm.Client) *TenantConfigHandler {
	return &TenantConfigHandler{
		db:           db,
		logger:       logger,
		tabepmClient: tabepmClient,
	}
}

// Helper: Convert []string to JSONArray
func stringArrayToJSONArray(arr []string) models.JSONArray {
	if arr == nil {
		return models.JSONArray{}
	}
	result := make(models.JSONArray, len(arr))
	for i, v := range arr {
		result[i] = v
	}
	return result
}

// Helper: Convert string (JSON) to JSONB
func stringToJSONB(s string) models.JSONB {
	if s == "" || s == "{}" {
		return models.JSONB{}
	}
	// Parse the JSON string into map
	var result models.JSONB
	if err := json.Unmarshal([]byte(s), &result); err != nil {
		return models.JSONB{}
	}
	return result
}

// CreateTenantConfig creates a new tenant configuration
func (h *TenantConfigHandler) CreateTenantConfig(c *gin.Context) {
	var req struct {
		TenantID                string   `json:"tenant_id" binding:"required"`
		TenantName              string   `json:"tenant_name" binding:"required"`
		Tier                    string   `json:"tier" binding:"required"`
		AllowedRoutes           []string `json:"allowed_routes"`
		BlockedRoutes           []string `json:"blocked_routes"`
		RoutePatterns           []string `json:"route_patterns"`
		EnabledExtensions       []string `json:"enabled_extensions"`
		CustomizationConfig     string   `json:"customization_config"`
		RateLimitPerMinute      int      `json:"rate_limit_per_minute"`
		RateLimitPerHour        int      `json:"rate_limit_per_hour"`
		BurstLimit              int      `json:"burst_limit"`
		CircuitBreakerEnabled   bool     `json:"circuit_breaker_enabled"`
		CircuitBreakerThreshold int      `json:"circuit_breaker_threshold"`
		CircuitBreakerTimeout   int      `json:"circuit_breaker_timeout"`
		CacheEnabled            bool     `json:"cache_enabled"`
		CacheTTL                int      `json:"cache_ttl"`
	}

	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_request",
			"message": err.Error(),
		})
		return
	}

	// Check if tenant config already exists
	var existing models.TenantConfig
	if err := h.db.Where("tenant_id = ?", req.TenantID).First(&existing).Error; err == nil {
		c.JSON(http.StatusConflict, gin.H{
			"error":   "tenant_exists",
			"message": "Configuration for this tenant already exists",
		})
		return
	}

	userEmail := c.GetString("user_email")

	config := models.TenantConfig{
		ID:                  uuid.New().String(),
		TenantID:            req.TenantID,
		TenantName:          req.TenantName,
		Tier:                req.Tier,
		Status:              "active",
		AllowedRoutes:       stringArrayToJSONArray(req.AllowedRoutes),
		BlockedRoutes:       stringArrayToJSONArray(req.BlockedRoutes),
		RoutePatterns:       stringArrayToJSONArray(req.RoutePatterns),
		EnabledExtensions:   stringArrayToJSONArray(req.EnabledExtensions),
		CustomizationConfig: stringToJSONB(req.CustomizationConfig),
		// Note: Rate limiting and circuit breaker fields not in DB schema
		CreatedBy: userEmail,
		UpdatedBy: userEmail,
		CreatedAt: time.Now(),
		UpdatedAt: time.Now(),
	}

	if err := h.db.Create(&config).Error; err != nil {
		h.logger.Error("Failed to create tenant config", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to create tenant configuration",
		})
		return
	}

	// Mirror tenant into TABEPM so the binding registry's foreign-key
	// constraints don't reject downstream customization bindings.
	// Best-effort: log a warning but don't fail the request if TABEPM is
	// unreachable (the tenant_configs row is the local source of truth and
	// can be reconciled later).
	if h.tabepmClient != nil {
		mirrorReq := tabepm.CreateTenantRequest{
			TenantID:   req.TenantID,
			TenantName: req.TenantName,
			PlanTier:   req.Tier,
		}
		if err := h.tabepmClient.CreateTenant(c.Request.Context(), mirrorReq, userEmail); err != nil {
			h.logger.Warn("Failed to mirror tenant into TABEPM (continuing)",
				zap.String("tenant_id", req.TenantID),
				zap.Error(err))
		} else {
			h.logger.Info("Mirrored tenant into TABEPM",
				zap.String("tenant_id", req.TenantID))
		}
	}

	c.JSON(http.StatusCreated, config)
}

// ListTenantConfigs lists all tenant configurations
func (h *TenantConfigHandler) ListTenantConfigs(c *gin.Context) {
	var configs []models.TenantConfig

	query := h.db.Model(&models.TenantConfig{})

	// Filter by tier
	if tier := c.Query("tier"); tier != "" {
		query = query.Where("tier = ?", tier)
	}

	// Filter by status
	if status := c.Query("status"); status != "" {
		query = query.Where("status = ?", status)
	}

	if err := query.Order("created_at DESC").Find(&configs).Error; err != nil {
		h.logger.Error("Failed to list tenant configs", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to retrieve tenant configurations",
		})
		return
	}

	c.JSON(http.StatusOK, configs)
}

// GetTenantConfig gets a specific tenant configuration
func (h *TenantConfigHandler) GetTenantConfig(c *gin.Context) {
	tenantID := c.Param("tenant_id")

	var config models.TenantConfig
	if err := h.db.Where("tenant_id = ?", tenantID).First(&config).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{
				"error":   "not_found",
				"message": "Tenant configuration not found",
			})
			return
		}
		h.logger.Error("Failed to get tenant config", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to retrieve tenant configuration",
		})
		return
	}

	c.JSON(http.StatusOK, config)
}

// UpdateTenantConfig updates tenant configuration
func (h *TenantConfigHandler) UpdateTenantConfig(c *gin.Context) {
	tenantID := c.Param("tenant_id")

	var req struct {
		TenantName              string   `json:"tenant_name"`
		Tier                    string   `json:"tier"`
		Status                  string   `json:"status"`
		AllowedRoutes           []string `json:"allowed_routes"`
		BlockedRoutes           []string `json:"blocked_routes"`
		RoutePatterns           []string `json:"route_patterns"`
		EnabledExtensions       []string `json:"enabled_extensions"`
		CustomizationConfig     string   `json:"customization_config"`
		RateLimitPerMinute      int      `json:"rate_limit_per_minute"`
		RateLimitPerHour        int      `json:"rate_limit_per_hour"`
		BurstLimit              int      `json:"burst_limit"`
		CircuitBreakerEnabled   bool     `json:"circuit_breaker_enabled"`
		CircuitBreakerThreshold int      `json:"circuit_breaker_threshold"`
		CircuitBreakerTimeout   int      `json:"circuit_breaker_timeout"`
		CacheEnabled            bool     `json:"cache_enabled"`
		CacheTTL                int      `json:"cache_ttl"`
	}

	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_request",
			"message": err.Error(),
		})
		return
	}

	var config models.TenantConfig
	if err := h.db.Where("tenant_id = ?", tenantID).First(&config).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{
				"error":   "not_found",
				"message": "Tenant configuration not found",
			})
			return
		}
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to retrieve tenant configuration",
		})
		return
	}

	userEmail := c.GetString("user_email")

	// Update fields
	updates := map[string]interface{}{
		"tenant_name":               req.TenantName,
		"tier":                      req.Tier,
		"status":                    req.Status,
		"allowed_routes":            req.AllowedRoutes,
		"blocked_routes":            req.BlockedRoutes,
		"route_patterns":            req.RoutePatterns,
		"enabled_extensions":        req.EnabledExtensions,
		"customization_config":      req.CustomizationConfig,
		"rate_limit_per_minute":     req.RateLimitPerMinute,
		"rate_limit_per_hour":       req.RateLimitPerHour,
		"burst_limit":               req.BurstLimit,
		"circuit_breaker_enabled":   req.CircuitBreakerEnabled,
		"circuit_breaker_threshold": req.CircuitBreakerThreshold,
		"circuit_breaker_timeout":   req.CircuitBreakerTimeout,
		"cache_enabled":             req.CacheEnabled,
		"cache_ttl":                 req.CacheTTL,
		"updated_by":                userEmail,
		"updated_at":                time.Now(),
	}

	if err := h.db.Model(&config).Updates(updates).Error; err != nil {
		h.logger.Error("Failed to update tenant config", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to update tenant configuration",
		})
		return
	}

	// Fetch updated config
	h.db.Where("tenant_id = ?", tenantID).First(&config)

	c.JSON(http.StatusOK, config)
}

// AddRoutePolicy adds a route-specific policy for a tenant
func (h *TenantConfigHandler) AddRoutePolicy(c *gin.Context) {
	tenantID := c.Param("tenant_id")

	var req struct {
		RoutePattern    string   `json:"route_pattern" binding:"required"`
		Method          string   `json:"method" binding:"required"`
		Allowed         bool     `json:"allowed"`
		RequireAuth     bool     `json:"require_auth"`
		AllowedRoles    []string `json:"allowed_roles"`
		CustomRateLimit *int     `json:"custom_rate_limit"`
		Description     string   `json:"description"`
	}

	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_request",
			"message": err.Error(),
		})
		return
	}

	// Verify tenant config exists
	var config models.TenantConfig
	if err := h.db.Where("tenant_id = ?", tenantID).First(&config).Error; err != nil {
		c.JSON(http.StatusNotFound, gin.H{
			"error":   "tenant_not_found",
			"message": "Tenant configuration not found",
		})
		return
	}

	userEmail := c.GetString("user_email")

	routePolicy := models.TenantRoutePolicy{
		ID:              uuid.New().String(),
		TenantID:        tenantID,
		RoutePattern:    req.RoutePattern,
		Method:          req.Method,
		Allowed:         req.Allowed,
		RequireAuth:     req.RequireAuth,
		AllowedRoles:    stringArrayToJSONArray(req.AllowedRoles),
		CustomRateLimit: req.CustomRateLimit,
		Description:     req.Description,
		CreatedBy:       userEmail,
		CreatedAt:       time.Now(),
		UpdatedAt:       time.Now(),
	}

	if err := h.db.Create(&routePolicy).Error; err != nil {
		h.logger.Error("Failed to create route policy", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to create route policy",
		})
		return
	}

	c.JSON(http.StatusCreated, routePolicy)
}

// ListRoutePolicies lists route policies for a tenant
func (h *TenantConfigHandler) ListRoutePolicies(c *gin.Context) {
	tenantID := c.Param("tenant_id")

	var policies []models.TenantRoutePolicy
	if err := h.db.Where("tenant_id = ?", tenantID).Order("created_at DESC").Find(&policies).Error; err != nil {
		h.logger.Error("Failed to list route policies", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to retrieve route policies",
		})
		return
	}

	c.JSON(http.StatusOK, policies)
}

// DeleteRoutePolicy deletes a route policy
func (h *TenantConfigHandler) DeleteRoutePolicy(c *gin.Context) {
	policyID := c.Param("policy_id")

	if err := h.db.Delete(&models.TenantRoutePolicy{}, "id = ?", policyID).Error; err != nil {
		h.logger.Error("Failed to delete route policy", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to delete route policy",
		})
		return
	}

	c.JSON(http.StatusOK, gin.H{
		"message": "Route policy deleted successfully",
	})
}
