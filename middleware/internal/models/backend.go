package models

import (
	"database/sql/driver"
	"encoding/json"
	"time"
)

// Backend represents a backend server in the pool (old model for compatibility)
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
	ActiveConnections int       `json:"active_connections" gorm:"default:0"`
	TotalRequests     int64     `json:"total_requests" gorm:"default:0"`
	FailedRequests    int64     `json:"failed_requests" gorm:"default:0"`
	
	// Version-aware fields
	ServiceVersion         string        `json:"service_version" gorm:"index"`
	APIVersion             string        `json:"api_version" gorm:"index"`
	SchemaID               string        `json:"schema_id" gorm:"index"`
	CompatibleAPIVersions  StringArray   `json:"compatible_api_versions" gorm:"type:text[]"`
	SupportedFeatures      StringArray   `json:"supported_features" gorm:"type:text[]"`
	BreakingChanges        StringArray   `json:"breaking_changes" gorm:"type:text[]"`
	
	// Metadata
	RouteID   string    `json:"route_id" gorm:"index"`
	CreatedAt time.Time `json:"created_at"`
	UpdatedAt time.Time `json:"updated_at"`
}

// StringArray is a custom type for PostgreSQL text[] arrays
type StringArray []string

// Value implements driver.Valuer interface for database writes
func (s StringArray) Value() (driver.Value, error) {
	if len(s) == 0 {
		return "{}", nil
	}
	return json.Marshal(s)
}

// Scan implements sql.Scanner interface for database reads
func (s *StringArray) Scan(value interface{}) error {
	if value == nil {
		*s = []string{}
		return nil
	}
	
	bytes, ok := value.([]byte)
	if !ok {
		return nil
	}
	
	return json.Unmarshal(bytes, s)
}
