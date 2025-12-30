package models

import (
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
)

// CustomizationRoute represents a reusable route definition for a customization
// Routes defined here are automatically available to all tenants with this customization
type CustomizationRoute struct {
	ID             uuid.UUID `json:"id" gorm:"type:uuid;primaryKey"`
	CustomizationID string    `json:"customization_id" gorm:"type:varchar(255);not null;index"`
	
	// Route definition
	RoutePath   string `json:"route_path" gorm:"type:varchar(500);not null"`
	RouteMethod string `json:"route_method" gorm:"type:varchar(10);not null;check:route_method IN ('GET','POST','PUT','PATCH','DELETE','*')"`
	
	// Metadata
	Description            string `json:"description" gorm:"type:text"`
	IsRequired             bool   `json:"is_required" gorm:"default:true"`
	RequiresAuthentication bool   `json:"requires_authentication" gorm:"default:true"`
	
	// Backend routing
	BackendService string `json:"backend_service" gorm:"type:varchar(255)"`
	BackendPath    string `json:"backend_path" gorm:"type:varchar(500)"`
	TimeoutMs      int    `json:"timeout_ms" gorm:"default:5000"`
	
	// Status
	IsActive bool `json:"is_active" gorm:"default:true;index"`
	
	// Audit fields
	CreatedAt time.Time `json:"created_at"`
	UpdatedAt time.Time `json:"updated_at"`
	CreatedBy string    `json:"created_by" gorm:"type:varchar(255)"`
	UpdatedBy string    `json:"updated_by" gorm:"type:varchar(255)"`
}

// TableName specifies the table name
func (CustomizationRoute) TableName() string {
	return "customization_routes"
}

// BeforeCreate hook to generate UUID
func (cr *CustomizationRoute) BeforeCreate(tx *gorm.DB) error {
	if cr.ID == uuid.Nil {
		cr.ID = uuid.New()
	}
	return nil
}

// CustomizationRouteCatalog represents the aggregated view of routes per customization
type CustomizationRouteCatalog struct {
	ID                     uuid.UUID `json:"id"`
	CustomizationID        string    `json:"customization_id"`
	RoutePath              string    `json:"route_path"`
	RouteMethod            string    `json:"route_method"`
	Description            string    `json:"description"`
	IsRequired             bool      `json:"is_required"`
	RequiresAuthentication bool      `json:"requires_authentication"`
	BackendService         string    `json:"backend_service"`
	BackendPath            string    `json:"backend_path"`
	IsActive               bool      `json:"is_active"`
	ActiveTenantCount      int       `json:"active_tenant_count"`
	ActiveTenants          []string  `json:"active_tenants" gorm:"type:text[]"`
}

// TableName for the view
func (CustomizationRouteCatalog) TableName() string {
	return "customization_route_catalog"
}

// TenantCustomizationRoute represents the tenant-specific view of customization routes
type TenantCustomizationRoute struct {
	TenantID               string     `json:"tenant_id"`
	CustomizationID        string     `json:"customization_id"`
	RoutePath              string     `json:"route_path"`
	RouteMethod            string     `json:"route_method"`
	Description            string     `json:"description"`
	IsRequired             bool       `json:"is_required"`
	RequiresAuthentication bool       `json:"requires_authentication"`
	BackendService         string     `json:"backend_service"`
	BackendPath            string     `json:"backend_path"`
	CustomizationActive    bool       `json:"customization_active"`
	ExpiresAt              *time.Time `json:"expires_at,omitempty"`
	AccessStatus           string     `json:"access_status"` // ACTIVE, INACTIVE, EXPIRED
}

// TableName for the view
func (TenantCustomizationRoute) TableName() string {
	return "tenant_customization_routes"
}

// RouteAccessResult represents the result of route access validation
type RouteAccessResult struct {
	CanAccess             bool     `json:"can_access"`
	MissingCustomizations []string `json:"missing_customizations"`
	ExpiredCustomizations []string `json:"expired_customizations"`
	Reason                string   `json:"reason"`
}
