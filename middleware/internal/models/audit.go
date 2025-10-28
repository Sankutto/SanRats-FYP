package models

import (
    "time"

    "github.com/google/uuid"
)

type CustomizationAuditLog struct {
    ID                uuid.UUID `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
    TenantID          uuid.UUID `gorm:"type:uuid;index" json:"tenant_id"`
    ExtensionPointKey string    `gorm:"type:varchar(255)" json:"extension_point_key"`
    RequestID         string    `gorm:"type:varchar(100)" json:"request_id"`
    ExecutionMode     string    `gorm:"type:varchar(20)" json:"execution_mode"`
    ExecutionTimeMs   int       `json:"execution_time_ms"`
    Status            string    `gorm:"type:varchar(20)" json:"status"`
    ErrorMessage      string    `gorm:"type:text" json:"error_message,omitempty"`
    CreatedAt         time.Time `json:"created_at"`
}

func (CustomizationAuditLog) TableName() string {
    return "customization_audit_log"
}
