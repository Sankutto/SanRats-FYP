package gateway

import (
	"net/http"
	"sanrats-middleware/internal/models"
	"time"

	"github.com/gin-gonic/gin"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

type CustomizationHandler struct {
	db  *gorm.DB
	log *zap.Logger
}

func NewCustomizationHandler(db *gorm.DB, log *zap.Logger) *CustomizationHandler {
	return &CustomizationHandler{
		db:  db,
		log: log,
	}
}

// ListCustomizations godoc
// @Summary List all customizations
// @Description Get a list of all customizations
// @Tags Customizations
// @Accept json
// @Produce json
// @Param tenant_id query string false "Filter by tenant ID"
// @Param status query string false "Filter by status"
// @Success 200 {array} models.Customization
// @Failure 500 {object} map[string]interface{}
// @Router /admin/api/v1/customizations [get]
func (h *CustomizationHandler) ListCustomizations(c *gin.Context) {
	var customizations []models.Customization
	
	query := h.db.Order("created_at DESC")
	
	// Apply filters
	if tenantID := c.Query("tenant_id"); tenantID != "" {
		query = query.Where("tenant_id = ?", tenantID)
	}
	
	if status := c.Query("status"); status != "" {
		query = query.Where("status = ?", status)
	}
	
	if err := query.Find(&customizations).Error; err != nil {
		h.log.Error("Failed to list customizations", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{"error": "Failed to list customizations"})
		return
	}
	
	c.JSON(http.StatusOK, customizations)
}

// GetCustomization godoc
// @Summary Get a customization by ID
// @Description Get a customization by its customization_id
// @Tags Customizations
// @Accept json
// @Produce json
// @Param customization_id path string true "Customization ID"
// @Success 200 {object} models.Customization
// @Failure 404 {object} map[string]interface{}
// @Failure 500 {object} map[string]interface{}
// @Router /admin/api/v1/customizations/{customization_id} [get]
func (h *CustomizationHandler) GetCustomization(c *gin.Context) {
	customizationID := c.Param("customization_id")
	
	var customization models.Customization
	if err := h.db.Where("customization_id = ?", customizationID).First(&customization).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{"error": "Customization not found"})
			return
		}
		h.log.Error("Failed to get customization", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{"error": "Failed to get customization"})
		return
	}
	
	c.JSON(http.StatusOK, customization)
}

// CreateCustomization godoc
// @Summary Create a new customization
// @Description Create a new customization for a tenant
// @Tags Customizations
// @Accept json
// @Produce json
// @Param customization body models.CreateCustomizationRequest true "Customization details"
// @Success 201 {object} models.Customization
// @Failure 400 {object} map[string]interface{}
// @Failure 500 {object} map[string]interface{}
// @Router /admin/api/v1/customizations [post]
func (h *CustomizationHandler) CreateCustomization(c *gin.Context) {
	var req models.CreateCustomizationRequest
	
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	
	// Check if customization_id already exists
	var existing models.Customization
	if err := h.db.Where("customization_id = ?", req.CustomizationID).First(&existing).Error; err == nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": "Customization ID already exists"})
		return
	}
	
	// Set default status if not provided
	if req.Status == "" {
		req.Status = "Pending"
	}
	
	// Set default version if not provided
	if req.Version == "" {
		req.Version = "1.0.0"
	}
	
	customization := models.Customization{
		CustomizationID: req.CustomizationID,
		TenantID:        req.TenantID,
		Name:            req.Name,
		Description:     req.Description,
		Type:            req.Type,
		Status:          req.Status,
		Config:          req.Config,
		Version:         req.Version,
	}
	
	if err := h.db.Create(&customization).Error; err != nil {
		h.log.Error("Failed to create customization", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{"error": "Failed to create customization"})
		return
	}
	
	h.log.Info("Customization created",
		zap.String("customization_id", customization.CustomizationID),
		zap.String("tenant_id", customization.TenantID))
	
	c.JSON(http.StatusCreated, customization)
}

// UpdateCustomization godoc
// @Summary Update a customization
// @Description Update an existing customization
// @Tags Customizations
// @Accept json
// @Produce json
// @Param customization_id path string true "Customization ID"
// @Param customization body models.UpdateCustomizationRequest true "Customization updates"
// @Success 200 {object} models.Customization
// @Failure 400 {object} map[string]interface{}
// @Failure 404 {object} map[string]interface{}
// @Failure 500 {object} map[string]interface{}
// @Router /admin/api/v1/customizations/{customization_id} [patch]
func (h *CustomizationHandler) UpdateCustomization(c *gin.Context) {
	customizationID := c.Param("customization_id")
	
	var req models.UpdateCustomizationRequest
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
		return
	}
	
	var customization models.Customization
	if err := h.db.Where("customization_id = ?", customizationID).First(&customization).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{"error": "Customization not found"})
			return
		}
		h.log.Error("Failed to find customization", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{"error": "Failed to find customization"})
		return
	}
	
	// Update fields if provided
	updates := make(map[string]interface{})
	
	if req.Name != "" {
		updates["name"] = req.Name
	}
	if req.Description != "" {
		updates["description"] = req.Description
	}
	if req.Type != "" {
		updates["type"] = req.Type
	}
	if req.Status != "" {
		updates["status"] = req.Status
		
		// Set approval timestamp if status changed to Approved
		if req.Status == "Approved" && customization.Status != "Approved" {
			now := time.Now()
			updates["approved_at"] = &now
			// TODO: Get user from context
			updates["approved_by"] = "admin"
		}
	}
	if req.Config != nil {
		updates["config"] = req.Config
	}
	if req.Version != "" {
		updates["version"] = req.Version
	}
	
	if len(updates) > 0 {
		if err := h.db.Model(&customization).Updates(updates).Error; err != nil {
			h.log.Error("Failed to update customization", zap.Error(err))
			c.JSON(http.StatusInternalServerError, gin.H{"error": "Failed to update customization"})
			return
		}
	}
	
	// Reload customization to get updated values
	if err := h.db.Where("customization_id = ?", customizationID).First(&customization).Error; err != nil {
		h.log.Error("Failed to reload customization", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{"error": "Failed to reload customization"})
		return
	}
	
	h.log.Info("Customization updated",
		zap.String("customization_id", customization.CustomizationID))
	
	c.JSON(http.StatusOK, customization)
}

// DeleteCustomization godoc
// @Summary Delete a customization
// @Description Delete a customization by ID
// @Tags Customizations
// @Accept json
// @Produce json
// @Param customization_id path string true "Customization ID"
// @Success 204
// @Failure 404 {object} map[string]interface{}
// @Failure 500 {object} map[string]interface{}
// @Router /admin/api/v1/customizations/{customization_id} [delete]
func (h *CustomizationHandler) DeleteCustomization(c *gin.Context) {
	customizationID := c.Param("customization_id")
	
	var customization models.Customization
	if err := h.db.Where("customization_id = ?", customizationID).First(&customization).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			c.JSON(http.StatusNotFound, gin.H{"error": "Customization not found"})
			return
		}
		h.log.Error("Failed to find customization", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{"error": "Failed to find customization"})
		return
	}
	
	if err := h.db.Delete(&customization).Error; err != nil {
		h.log.Error("Failed to delete customization", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{"error": "Failed to delete customization"})
		return
	}
	
	h.log.Info("Customization deleted",
		zap.String("customization_id", customizationID))
	
	c.Status(http.StatusNoContent)
}

// GetTenantCustomizations godoc
// @Summary Get customizations for a tenant
// @Description Get all customizations for a specific tenant
// @Tags Customizations
// @Accept json
// @Produce json
// @Param tenant_id path string true "Tenant ID"
// @Success 200 {array} models.Customization
// @Failure 500 {object} map[string]interface{}
// @Router /admin/api/v1/customizations/tenant/{tenant_id} [get]
func (h *CustomizationHandler) GetTenantCustomizations(c *gin.Context) {
	tenantID := c.Param("tenant_id")
	
	var customizations []models.Customization
	if err := h.db.Where("tenant_id = ?", tenantID).Order("created_at DESC").Find(&customizations).Error; err != nil {
		h.log.Error("Failed to get tenant customizations", zap.Error(err))
		c.JSON(http.StatusInternalServerError, gin.H{"error": "Failed to get tenant customizations"})
		return
	}
	
	c.JSON(http.StatusOK, customizations)
}
