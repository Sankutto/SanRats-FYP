package models

import (
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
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

// AuditLog tracks all admin actions for security and compliance
type AuditLog struct {
	ID           uuid.UUID     `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	UserID       string        `gorm:"type:varchar(255);index:idx_audit_user" json:"user_id"`
	Email        string        `gorm:"type:varchar(255)" json:"email"`
	Role         string        `gorm:"type:varchar(50)" json:"role"`
	Action       string        `gorm:"type:varchar(50);not null;index:idx_audit_action" json:"action"` // GET, POST, PUT, DELETE
	Resource     string        `gorm:"type:varchar(500);not null" json:"resource"`                     // URL path
	IPAddress    string        `gorm:"type:varchar(50)" json:"ip_address"`
	UserAgent    string        `gorm:"type:varchar(500)" json:"user_agent"`
	RequestBody  string        `gorm:"type:text" json:"request_body,omitempty"` // Sensitive data
	ResponseCode int           `gorm:"not null" json:"response_code"`
	Duration     time.Duration `gorm:"type:bigint" json:"duration"` // In nanoseconds
	Success      bool          `gorm:"default:false;index:idx_audit_success" json:"success"`
	Timestamp    time.Time     `gorm:"not null;index:idx_audit_timestamp" json:"timestamp"`
	CreatedAt    time.Time     `json:"created_at"`
}

// TableName overrides the table name
func (AuditLog) TableName() string {
	return "audit_logs"
}

// BeforeCreate hook
func (a *AuditLog) BeforeCreate(tx *gorm.DB) error {
	if a.ID == uuid.Nil {
		a.ID = uuid.New()
	}
	return nil
}
