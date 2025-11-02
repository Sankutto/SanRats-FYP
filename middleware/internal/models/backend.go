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

// TableName overrides the table name
func (Backend) TableName() string {
	return "backends"
}
