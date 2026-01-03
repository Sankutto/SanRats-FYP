package models

import (
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
)

// Route represents an API route configuration (old model for compatibility)
type Route struct {
	ID          string    `json:"id" gorm:"primaryKey"`
	Path        string    `json:"path" gorm:"not null;index"`       // e.g., /api/users
	BackendPath string    `json:"backend_path"`                      // Path on backend service, e.g., /api/demo/employees/list
	Method      string    `json:"method" gorm:"not null;index"`     // GET, POST, etc.
	StripPrefix bool      `json:"strip_prefix" gorm:"default:false"` // Strip /api prefix
	
	// Load balancing
	Strategy string `json:"strategy" gorm:"default:round-robin"` // round-robin, least-connections, weighted
	
	// Backends
	Backends []Backend `json:"backends" gorm:"foreignKey:RouteID"`
	
	// Retry configuration
	MaxRetries      int `json:"max_retries" gorm:"default:3"`
	RetryTimeout    int `json:"retry_timeout" gorm:"default:1"` // seconds
	
	// Timeout configuration
	RequestTimeout  int `json:"request_timeout" gorm:"default:30"`  // seconds
	ResponseTimeout int `json:"response_timeout" gorm:"default:30"` // seconds
	
	// Circuit breaker
	CircuitBreakerEnabled   bool `json:"circuit_breaker_enabled" gorm:"default:true"`
	CircuitBreakerThreshold int  `json:"circuit_breaker_threshold" gorm:"default:5"`
	CircuitBreakerTimeout   int  `json:"circuit_breaker_timeout" gorm:"default:60"` // seconds
	
	// Rate limiting
	RateLimitEnabled bool `json:"rate_limit_enabled" gorm:"default:false"`
	RateLimitRPS     int  `json:"rate_limit_rps" gorm:"default:100"`
	
	// Customization requirements
	RequiredCustomizationIDs []string `json:"required_customization_ids" gorm:"type:text[]"` // PostgreSQL array of customization IDs
	AllowWithoutCustomization bool    `json:"allow_without_customization" gorm:"default:false"` // Allow access even if customizations missing
	
	// Metadata
	IsActive  bool      `json:"is_active" gorm:"default:true"`
	TenantID  string    `json:"tenant_id" gorm:"index"`
	CreatedAt time.Time `json:"created_at"`
	UpdatedAt time.Time `json:"updated_at"`
}

func (Route) TableName() string {
    return "routes"
}

// RateLimitRule defines rate limiting configuration
type RateLimitRule struct {
    ID           uuid.UUID      `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
    TenantID     uuid.UUID      `gorm:"type:uuid;index" json:"tenant_id"`
    Path         string         `gorm:"type:varchar(500)" json:"path"`
    RequestLimit int            `gorm:"not null" json:"request_limit"`
    WindowSize   int            `gorm:"not null" json:"window_size"` // seconds
    BurstSize    int            `gorm:"default:0" json:"burst_size"`
    IsActive     bool           `gorm:"default:true" json:"is_active"`
    CreatedAt    time.Time      `json:"created_at"`
    UpdatedAt    time.Time      `json:"updated_at"`
    DeletedAt    gorm.DeletedAt `gorm:"index" json:"-"`
}

func (RateLimitRule) TableName() string {
    return "rate_limit_rules"
}

// LoadBalancerConfig defines load balancing strategy
type LoadBalancerConfig struct {
    ID        uuid.UUID              `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
    RouteID   uuid.UUID              `gorm:"type:uuid;not null" json:"route_id"`
    Strategy  string                 `gorm:"type:varchar(50);not null" json:"strategy"` // ROUND_ROBIN, LEAST_CONN, IP_HASH
    Backends  []string               `gorm:"type:jsonb;not null" json:"backends"`
    HealthCheck map[string]interface{} `gorm:"type:jsonb" json:"health_check"`
    CreatedAt time.Time              `json:"created_at"`
    UpdatedAt time.Time              `json:"updated_at"`
    DeletedAt gorm.DeletedAt         `gorm:"index" json:"-"`
}

func (LoadBalancerConfig) TableName() string {
    return "load_balancer_configs"
}