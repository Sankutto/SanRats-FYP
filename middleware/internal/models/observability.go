package models

import (
	"time"
)

// MetricsLog represents system metrics and observability data
type MetricsLog struct {
	ID                string    `json:"id" gorm:"primaryKey;type:uuid"`
	TenantID          string    `json:"tenant_id" gorm:"index;not null"`
	MetricType        string    `json:"metric_type" gorm:"index;not null"` // request, error, latency, circuit_breaker, rate_limit
	ServiceName       string    `json:"service_name" gorm:"index"`
	Endpoint          string    `json:"endpoint"`
	
	// Metric Values
	Value             float64   `json:"value"`
	Unit              string    `json:"unit"` // ms, count, percentage
	Status            string    `json:"status"` // success, error, warning
	
	// Context
	CustomizationID   string    `json:"customization_id,omitempty"`
	ErrorMessage      string    `json:"error_message,omitempty"`
	RequestID         string    `json:"request_id,omitempty"`
	UserID            string    `json:"user_id,omitempty"`
	
	// Metadata
	AdditionalData    string    `json:"additional_data" gorm:"type:jsonb"`
	Timestamp         time.Time `json:"timestamp" gorm:"index"`
}

// SystemHealth represents overall system health status
type SystemHealth struct {
	ID                   string    `json:"id" gorm:"primaryKey;type:uuid"`
	ComponentName        string    `json:"component_name" gorm:"index;not null"` // gateway, database, redis, opa
	Status               string    `json:"status" gorm:"not null"` // healthy, degraded, down
	ResponseTimeMs       float64   `json:"response_time_ms"`
	ErrorRate            float64   `json:"error_rate"` // percentage
	CPU                  float64   `json:"cpu"` // percentage
	Memory               float64   `json:"memory"` // percentage
	
	// Additional Info
	Message              string    `json:"message"`
	LastHealthCheck      time.Time `json:"last_health_check"`
	UpdatedAt            time.Time `json:"updated_at"`
}

func (MetricsLog) TableName() string {
	return "metrics_logs"
}

func (SystemHealth) TableName() string {
	return "system_health"
}
