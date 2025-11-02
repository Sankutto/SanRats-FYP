package models

import (
	"time"
)

// Backend represents a backend server in the pool
type Backend struct {
	ID       string    `json:"id" gorm:"primaryKey"`
	Name     string    `json:"name" gorm:"not null"`
	URL      string    `json:"url" gorm:"not null"` // e.g., http://localhost:8081
	Weight   int       `json:"weight" gorm:"default:1"`
	IsActive bool      `json:"is_active" gorm:"default:true"`
	
	// Health check fields
	IsHealthy          bool      `json:"is_healthy" gorm:"default:true"`
	LastHealthCheck    time.Time `json:"last_health_check"`
	HealthCheckURL     string    `json:"health_check_url"`     // e.g., /health
	HealthCheckTimeout int       `json:"health_check_timeout"` // seconds
	
	// Connection tracking
	ActiveConnections int       `json:"active_connections" gorm:"-"` // Not stored in DB
	TotalRequests     int64     `json:"total_requests" gorm:"default:0"`
	FailedRequests    int64     `json:"failed_requests" gorm:"default:0"`
	
	// Metadata
	RouteID   string    `json:"route_id" gorm:"index"`
	CreatedAt time.Time `json:"created_at"`
	UpdatedAt time.Time `json:"updated_at"`
}

// Route represents an API route configuration
type Route struct {
	ID          string    `json:"id" gorm:"primaryKey"`
	Path        string    `json:"path" gorm:"not null;index"`       // e.g., /api/users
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
	
	// Metadata
	IsActive  bool      `json:"is_active" gorm:"default:true"`
	TenantID  string    `json:"tenant_id" gorm:"index"`
	CreatedAt time.Time `json:"created_at"`
	UpdatedAt time.Time `json:"updated_at"`
}

// TableName overrides the table name
func (Backend) TableName() string {
	return "backends"
}

func (Route) TableName() string {
	return "routes"
}
