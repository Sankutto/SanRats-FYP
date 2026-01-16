package models

import (
	"database/sql/driver"
	"encoding/json"
	"time"

	"github.com/google/uuid"
)

// JSONBMap is a custom type for JSONB columns
type JSONBMap map[string]interface{}

// Scan implements the sql.Scanner interface
func (j *JSONBMap) Scan(value interface{}) error {
	if value == nil {
		*j = make(map[string]interface{})
		return nil
	}
	bytes, ok := value.([]byte)
	if !ok {
		return nil
	}
	return json.Unmarshal(bytes, j)
}

// Value implements the driver.Valuer interface
func (j JSONBMap) Value() (driver.Value, error) {
	if j == nil {
		return nil, nil
	}
	return json.Marshal(j)
}

// Customization represents a tenant-specific customization in the system
type Customization struct {
	ID              uuid.UUID  `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	CustomizationID string     `gorm:"type:varchar(255);unique;not null" json:"customization_id"`
	TenantID        string     `gorm:"type:varchar(255);not null;index" json:"tenant_id"`
	Name            string     `gorm:"type:varchar(255);not null" json:"name"`
	Description     string     `gorm:"type:text" json:"description"`
	Type            string     `gorm:"type:varchar(100)" json:"type"`                    // Feature, Business Logic, Integration, Workflow, Security
	Status          string     `gorm:"type:varchar(50);default:'Pending'" json:"status"` // Pending, Approved, Rejected, Disabled
	Config          JSONBMap   `gorm:"type:jsonb" json:"config"`
	Version         string     `gorm:"type:varchar(50)" json:"version"`
	CreatedAt       time.Time  `json:"created_at"`
	UpdatedAt       time.Time  `json:"updated_at"`
	ApprovedAt      *time.Time `json:"approved_at,omitempty"`
	ApprovedBy      string     `gorm:"type:varchar(255)" json:"approved_by,omitempty"`
}

func (Customization) TableName() string {
	return "customizations"
}

// CreateCustomizationRequest represents the request body for creating a customization
type CreateCustomizationRequest struct {
	CustomizationID string                 `json:"customization_id" binding:"required"`
	TenantID        string                 `json:"tenant_id" binding:"required"`
	Name            string                 `json:"name" binding:"required"`
	Description     string                 `json:"description"`
	Type            string                 `json:"type" binding:"required"`
	Status          string                 `json:"status"`
	Config          map[string]interface{} `json:"config"`
	Version         string                 `json:"version"`
}

// UpdateCustomizationRequest represents the request body for updating a customization
type UpdateCustomizationRequest struct {
	Name        string                 `json:"name,omitempty"`
	Description string                 `json:"description,omitempty"`
	Type        string                 `json:"type,omitempty"`
	Status      string                 `json:"status,omitempty"`
	Config      map[string]interface{} `json:"config,omitempty"`
	Version     string                 `json:"version,omitempty"`
}
