package models

import (
    "time"

    "github.com/google/uuid"
    "gorm.io/gorm"
)

// Route defines API routing configuration
type Route struct {
    ID               uuid.UUID      `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
    TenantID         uuid.UUID      `gorm:"type:uuid;index" json:"tenant_id"`
    Path             string         `gorm:"type:varchar(500);not null" json:"path"`
    Method           string         `gorm:"type:varchar(10);not null" json:"method"` // GET, POST, PUT, DELETE, ANY
    Backend          string         `gorm:"type:varchar(500);not null" json:"backend"`
    StripPrefix      bool           `gorm:"default:false" json:"strip_prefix"`
    Priority         int            `gorm:"default:0" json:"priority"`
    Timeout          int            `gorm:"default:30" json:"timeout"` // seconds
    RateLimitEnabled bool           `gorm:"default:false" json:"rate_limit_enabled"`
    IsActive         bool           `gorm:"default:true" json:"is_active"`
    Metadata         map[string]interface{} `gorm:"type:jsonb" json:"metadata"`
    CreatedAt        time.Time      `json:"created_at"`
    UpdatedAt        time.Time      `json:"updated_at"`
    DeletedAt        gorm.DeletedAt `gorm:"index" json:"-"`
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