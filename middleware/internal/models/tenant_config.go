package models

import (
	"time"
)

// TenantConfig represents tenant-specific configuration and policy assignments
type TenantConfig struct {
	ID              string    `json:"id" gorm:"primaryKey;type:uuid"`
	TenantID        string    `json:"tenant_id" gorm:"unique;not null"`
	TenantName      string    `json:"tenant_name" gorm:"not null"`
	Tier            string    `json:"tier" gorm:"not null"` // free, basic, pro, enterprise
	Status          string    `json:"status" gorm:"not null"` // active, suspended, inactive
	
	// Route Configuration (JSON arrays)
	AllowedRoutes   JSONArray  `json:"allowed_routes" gorm:"type:jsonb;default:'[]'"`
	BlockedRoutes   JSONArray  `json:"blocked_routes" gorm:"type:jsonb;default:'[]'"`
	RoutePatterns   JSONArray  `json:"route_patterns" gorm:"type:jsonb;default:'[]'"`
	
	// Service Customization
	EnabledExtensions    JSONArray  `json:"enabled_extensions" gorm:"type:jsonb;default:'[]'"`
	CustomizationConfig  JSONB      `json:"customization_config" gorm:"type:jsonb;default:'{}'"`
	
	// Rate Limiting (not in DB schema - ignored)
	RateLimitPerMinute   int    `json:"rate_limit_per_minute" gorm:"-"`
	RateLimitPerHour     int    `json:"rate_limit_per_hour" gorm:"-"`
	BurstLimit           int    `json:"burst_limit" gorm:"-"`
	
	// Circuit Breaker Settings (not in DB schema - ignored)
	CircuitBreakerEnabled       bool   `json:"circuit_breaker_enabled" gorm:"-"`
	CircuitBreakerThreshold     int    `json:"circuit_breaker_threshold" gorm:"-"`
	CircuitBreakerTimeout       int    `json:"circuit_breaker_timeout" gorm:"-"` // seconds
	
	// Caching Settings (not in DB schema - ignored)
	CacheEnabled         bool   `json:"cache_enabled" gorm:"-"`
	CacheTTL             int    `json:"cache_ttl" gorm:"-"` // seconds
	
	// Metadata
	CreatedBy       string    `json:"created_by"`
	UpdatedBy       string    `json:"updated_by"`
	CreatedAt       time.Time `json:"created_at"`
	UpdatedAt       time.Time `json:"updated_at"`
}

// TenantRoutePolicy represents route-specific policies for a tenant
type TenantRoutePolicy struct {
	ID          string      `json:"id" gorm:"primaryKey;type:uuid"`
	TenantID    string      `json:"tenant_id" gorm:"index;not null"`
	RoutePattern string     `json:"route_pattern" gorm:"not null"` // e.g., "/api/users/*"
	Method      string      `json:"method"` // GET, POST, PUT, DELETE, * (all)
	Allowed     bool        `json:"allowed"`
	
	// Access Control
	RequireAuth      bool       `json:"require_auth"`
	AllowedRoles     JSONArray  `json:"allowed_roles" gorm:"type:jsonb;default:'[]'"`
	
	// Rate Limiting (override tenant defaults)
	CustomRateLimit  *int     `json:"custom_rate_limit,omitempty"`
	
	// Metadata
	Description string    `json:"description"`
	CreatedBy   string    `json:"created_by"`
	CreatedAt   time.Time `json:"created_at"`
	UpdatedAt   time.Time `json:"updated_at"`
}

// TableName overrides the table name
func (TenantConfig) TableName() string {
	return "tenant_configs"
}

func (TenantRoutePolicy) TableName() string {
	return "tenant_route_policies"
}
