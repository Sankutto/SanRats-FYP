package models

import (
    "time"

    "github.com/google/uuid"
    "gorm.io/gorm"
)

type TenantCustomization struct {
    ID                 uuid.UUID              `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
    TenantID           uuid.UUID              `gorm:"type:uuid;not null;index:idx_tenant_extension" json:"tenant_id"`
    ExtensionPointKey  string                 `gorm:"type:varchar(255);not null;index:idx_tenant_extension" json:"extension_point_key"`
    CustomizationName  string                 `gorm:"type:varchar(255);not null" json:"customization_name"`
    CustomizationType  string                 `gorm:"type:varchar(50);not null" json:"customization_type"`
    EndpointURL        string                 `gorm:"type:varchar(500)" json:"endpoint_url"`
    AuthConfig         map[string]interface{} `gorm:"type:jsonb" json:"auth_config"`
    Config             map[string]interface{} `gorm:"type:jsonb" json:"config"`
    TimeoutMs          int                    `gorm:"default:5000" json:"timeout_ms"`
    RetryPolicy        string                 `gorm:"type:varchar(50);default:'FALLBACK_TO_DEFAULT'" json:"retry_policy"`
    IsActive           bool                   `gorm:"default:true" json:"is_active"`
    Mode               string                 `gorm:"type:varchar(20);default:'CUSTOM'" json:"mode"`
    CreatedAt          time.Time              `json:"created_at"`
    UpdatedAt          time.Time              `json:"updated_at"`
    DeletedAt          gorm.DeletedAt         `gorm:"index" json:"-"`

    // Relationships
    Tenant         Tenant         `gorm:"foreignKey:TenantID" json:"-"`
    ExtensionPoint ExtensionPoint `gorm:"foreignKey:ExtensionPointKey;references:Key" json:"-"`
}

func (TenantCustomization) TableName() string {
    return "tenant_customizations"
}
