package gateway

import (
	"net/http"
	"time"

	"sanrats-middleware/internal/models"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

// CustomizationRouteHandler handles customization route management
type CustomizationRouteHandler struct {
	db     *gorm.DB
	logger *zap.Logger
}

// NewCustomizationRouteHandler creates a new handler
func NewCustomizationRouteHandler(db *gorm.DB, logger *zap.Logger) *CustomizationRouteHandler {
	return &CustomizationRouteHandler{
		db:     db,
		logger: logger,
	}
}

// ListCustomizationRoutes lists all routes for a customization
func (h *CustomizationRouteHandler) ListCustomizationRoutes(c *gin.Context) {
	customizationID := c.Param("customization_id")
	
	var routes []models.CustomizationRoute
	query := h.db.Where("customization_id = ?", customizationID)
	
	// Optional filters
	if isActive := c.Query("is_active"); isActive != "" {
		query = query.Where("is_active = ?", isActive == "true")
	}
	
	if err := query.Order("route_path, route_method").Find(&routes).Error; err != nil {
		h.logger.Error("Failed to list customization routes",
			zap.Error(err),
			zap.String("customization_id", customizationID))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to retrieve customization routes",
		})
		return
	}
	
	c.JSON(http.StatusOK, gin.H{
		"customization_id": customizationID,
		"routes":           routes,
		"count":            len(routes),
	})
}

// GetCustomizationRoute gets a specific route
func (h *CustomizationRouteHandler) GetCustomizationRoute(c *gin.Context) {
	routeID := c.Param("route_id")
	
	var route models.CustomizationRoute
	if err := h.db.Where("id = ?", routeID).First(&route).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{
				"error":   "not_found",
				"message": "Customization route not found",
			})
			return
		}
		
		h.logger.Error("Failed to get customization route",
			zap.Error(err),
			zap.String("route_id", routeID))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to retrieve customization route",
		})
		return
	}
	
	c.JSON(http.StatusOK, route)
}

// CreateCustomizationRoute creates a new customization route
func (h *CustomizationRouteHandler) CreateCustomizationRoute(c *gin.Context) {
	var req struct {
		CustomizationID        string `json:"customization_id" binding:"required"`
		RoutePath              string `json:"route_path" binding:"required"`
		RouteMethod            string `json:"route_method" binding:"required"`
		Description            string `json:"description"`
		IsRequired             *bool  `json:"is_required"`
		RequiresAuthentication *bool  `json:"requires_authentication"`
		BackendService         string `json:"backend_service"`
		BackendPath            string `json:"backend_path"`
		TimeoutMs              *int   `json:"timeout_ms"`
		IsActive               *bool  `json:"is_active"`
	}
	
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_request",
			"message": err.Error(),
		})
		return
	}
	
	// Check for duplicate
	var existing models.CustomizationRoute
	if err := h.db.Where("customization_id = ? AND route_path = ? AND route_method = ?",
		req.CustomizationID, req.RoutePath, req.RouteMethod).
		First(&existing).Error; err == nil {
		c.JSON(http.StatusConflict, gin.H{
			"error":   "route_exists",
			"message": "A route with this path and method already exists for this customization",
		})
		return
	}
	
	userEmail := c.GetString("user_email")
	
	// Set defaults
	isRequired := true
	if req.IsRequired != nil {
		isRequired = *req.IsRequired
	}
	
	requiresAuth := true
	if req.RequiresAuthentication != nil {
		requiresAuth = *req.RequiresAuthentication
	}
	
	timeoutMs := 5000
	if req.TimeoutMs != nil {
		timeoutMs = *req.TimeoutMs
	}
	
	isActive := true
	if req.IsActive != nil {
		isActive = *req.IsActive
	}
	
	route := models.CustomizationRoute{
		ID:                     uuid.New(),
		CustomizationID:        req.CustomizationID,
		RoutePath:              req.RoutePath,
		RouteMethod:            req.RouteMethod,
		Description:            req.Description,
		IsRequired:             isRequired,
		RequiresAuthentication: requiresAuth,
		BackendService:         req.BackendService,
		BackendPath:            req.BackendPath,
		TimeoutMs:              timeoutMs,
		IsActive:               isActive,
		CreatedAt:              time.Now(),
		UpdatedAt:              time.Now(),
		CreatedBy:              userEmail,
	}
	
	if err := h.db.Create(&route).Error; err != nil {
		h.logger.Error("Failed to create customization route",
			zap.Error(err),
			zap.String("customization_id", req.CustomizationID),
			zap.String("route_path", req.RoutePath))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to create customization route",
		})
		return
	}
	
	h.logger.Info("Customization route created",
		zap.String("route_id", route.ID.String()),
		zap.String("customization_id", route.CustomizationID),
		zap.String("route_path", route.RoutePath),
		zap.String("created_by", userEmail))
	
	c.JSON(http.StatusCreated, route)
}

// UpdateCustomizationRoute updates an existing route
func (h *CustomizationRouteHandler) UpdateCustomizationRoute(c *gin.Context) {
	routeID := c.Param("route_id")
	
	var route models.CustomizationRoute
	if err := h.db.Where("id = ?", routeID).First(&route).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{
				"error":   "not_found",
				"message": "Customization route not found",
			})
			return
		}
		
		h.logger.Error("Failed to find customization route",
			zap.Error(err),
			zap.String("route_id", routeID))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to retrieve customization route",
		})
		return
	}
	
	var req struct {
		Description            *string `json:"description"`
		IsRequired             *bool   `json:"is_required"`
		RequiresAuthentication *bool   `json:"requires_authentication"`
		BackendService         *string `json:"backend_service"`
		BackendPath            *string `json:"backend_path"`
		TimeoutMs              *int    `json:"timeout_ms"`
		IsActive               *bool   `json:"is_active"`
	}
	
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{
			"error":   "invalid_request",
			"message": err.Error(),
		})
		return
	}
	
	// Update fields
	if req.Description != nil {
		route.Description = *req.Description
	}
	if req.IsRequired != nil {
		route.IsRequired = *req.IsRequired
	}
	if req.RequiresAuthentication != nil {
		route.RequiresAuthentication = *req.RequiresAuthentication
	}
	if req.BackendService != nil {
		route.BackendService = *req.BackendService
	}
	if req.BackendPath != nil {
		route.BackendPath = *req.BackendPath
	}
	if req.TimeoutMs != nil {
		route.TimeoutMs = *req.TimeoutMs
	}
	if req.IsActive != nil {
		route.IsActive = *req.IsActive
	}
	
	route.UpdatedAt = time.Now()
	route.UpdatedBy = c.GetString("user_email")
	
	if err := h.db.Save(&route).Error; err != nil {
		h.logger.Error("Failed to update customization route",
			zap.Error(err),
			zap.String("route_id", routeID))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to update customization route",
		})
		return
	}
	
	h.logger.Info("Customization route updated",
		zap.String("route_id", routeID),
		zap.String("updated_by", route.UpdatedBy))
	
	c.JSON(http.StatusOK, route)
}

// DeleteCustomizationRoute deletes a route
func (h *CustomizationRouteHandler) DeleteCustomizationRoute(c *gin.Context) {
	routeID := c.Param("route_id")
	
	result := h.db.Where("id = ?", routeID).Delete(&models.CustomizationRoute{})
	if result.Error != nil {
		h.logger.Error("Failed to delete customization route",
			zap.Error(result.Error),
			zap.String("route_id", routeID))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to delete customization route",
		})
		return
	}
	
	if result.RowsAffected == 0 {
		c.JSON(http.StatusNotFound, gin.H{
			"error":   "not_found",
			"message": "Customization route not found",
		})
		return
	}
	
	h.logger.Info("Customization route deleted",
		zap.String("route_id", routeID),
		zap.String("deleted_by", c.GetString("user_email")))
	
	c.JSON(http.StatusOK, gin.H{
		"message": "Customization route deleted successfully",
	})
}

// GetTenantCustomizationRoutes gets all available routes for a tenant based on their customizations
func (h *CustomizationRouteHandler) GetTenantCustomizationRoutes(c *gin.Context) {
	tenantID := c.Param("tenant_id")
	
	var routes []models.TenantCustomizationRoute
	query := h.db.Table("tenant_customization_routes").
		Where("tenant_id = ?", tenantID)
	
	// Optional filters
	if customizationID := c.Query("customization_id"); customizationID != "" {
		query = query.Where("customization_id = ?", customizationID)
	}
	
	if accessStatus := c.Query("access_status"); accessStatus != "" {
		query = query.Where("access_status = ?", accessStatus)
	}
	
	if err := query.Order("route_path, route_method").Find(&routes).Error; err != nil {
		h.logger.Error("Failed to get tenant customization routes",
			zap.Error(err),
			zap.String("tenant_id", tenantID))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to retrieve tenant routes",
		})
		return
	}
	
	c.JSON(http.StatusOK, gin.H{
		"tenant_id": tenantID,
		"routes":    routes,
		"count":     len(routes),
	})
}

// GetRouteCatalog gets the catalog of all customization routes with usage stats
func (h *CustomizationRouteHandler) GetRouteCatalog(c *gin.Context) {
	var catalog []models.CustomizationRouteCatalog
	query := h.db.Table("customization_route_catalog")
	
	// Optional filters
	if customizationID := c.Query("customization_id"); customizationID != "" {
		query = query.Where("customization_id = ?", customizationID)
	}
	
	if isActive := c.Query("is_active"); isActive != "" {
		query = query.Where("is_active = ?", isActive == "true")
	}
	
	if err := query.Order("customization_id, route_path").Find(&catalog).Error; err != nil {
		h.logger.Error("Failed to get route catalog", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{
			"error":   "database_error",
			"message": "Failed to retrieve route catalog",
		})
		return
	}
	
	c.JSON(http.StatusOK, gin.H{
		"catalog": catalog,
		"count":   len(catalog),
	})
}
