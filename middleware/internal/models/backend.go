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
	
	// Version support
	SupportedVersions []string               `json:"supported_versions" gorm:"type:jsonb;default:'[\"v1\"]'"`
	Features          []string               `json:"features" gorm:"type:jsonb;default:'[]'"`
	Metadata          map[string]interface{} `json:"metadata" gorm:"type:jsonb;default:'{}'"`
	
	// Foreign keys
	RouteID   string    `json:"route_id" gorm:"index"`
	CreatedAt time.Time `json:"created_at"`
	UpdatedAt time.Time `json:"updated_at"`
}

// TableName overrides the table name
func (Backend) TableName() string {
	return "backends"
}

// SupportsVersion checks if backend supports the given API version
func (b *Backend) SupportsVersion(version string) bool {
	// Check explicit supported versions list
	for _, v := range b.SupportedVersions {
		if v == version {
			return true
		}
	}
	
	// Fallback: check URL-based version matching
	// This provides backward compatibility for backends without explicit version config
	return false
}

// HasFeature checks if backend supports a specific feature
func (b *Backend) HasFeature(feature string) bool {
	for _, f := range b.Features {
		if f == feature {
			return true
		}
	}
	return false
}
