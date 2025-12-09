package models

import (
	"crypto/sha256"
	"database/sql/driver"
	"encoding/json"
	"fmt"
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
)

// SchemaVersion represents a versioned OpenAPI schema
type SchemaVersion struct {
	ID              string          `json:"id" gorm:"primaryKey"`
	ServiceName     string          `json:"service_name" gorm:"not null;index:idx_schema_service_version"`
	Version         string          `json:"version" gorm:"not null;index:idx_schema_service_version"`    // e.g., "2.0.0"
	APIVersion      string          `json:"api_version" gorm:"not null;index"`                           // e.g., "v2"
	OpenAPISpec     JSONMap         `json:"openapi_spec" gorm:"type:jsonb;not null"`                     // Full OpenAPI 3.x spec
	SchemaHash      string          `json:"schema_hash" gorm:"not null;index"`                           // SHA-256 hash for deduplication
	BreakingChanges StringArray     `json:"breaking_changes" gorm:"type:text[]"`                         // Array of breaking change IDs
	PreviousVersion string          `json:"previous_version"`                                            // Link to previous version
	RegisteredAt    time.Time       `json:"registered_at" gorm:"not null"`
	RegisteredBy    string          `json:"registered_by" gorm:"not null"`                               // User/system that registered
	IsActive        bool            `json:"is_active" gorm:"default:true;index"`
	UpdatedAt       time.Time       `json:"updated_at"`
}

// JSONMap is a custom type for JSONB fields
type JSONMap map[string]interface{}

// Value implements driver.Valuer interface for database writes
func (j JSONMap) Value() (driver.Value, error) {
	if len(j) == 0 {
		return "{}", nil
	}
	return json.Marshal(j)
}

// Scan implements sql.Scanner interface for database reads
func (j *JSONMap) Scan(value interface{}) error {
	if value == nil {
		*j = make(map[string]interface{})
		return nil
	}
	
	var bytes []byte
	switch v := value.(type) {
	case []byte:
		bytes = v
	case string:
		// Handle SQLite which returns string instead of []byte
		bytes = []byte(v)
	default:
		return fmt.Errorf("failed to scan JSONMap: expected []byte or string, got %T", value)
	}
	
	return json.Unmarshal(bytes, j)
}

// TableName overrides the table name
func (SchemaVersion) TableName() string {
	return "schema_versions"
}

// BeforeCreate generates ID and calculates schema hash
func (s *SchemaVersion) BeforeCreate(tx *gorm.DB) error {
	if s.ID == "" {
		s.ID = uuid.New().String()
	}
	
	if s.SchemaHash == "" {
		hash, err := s.CalculateHash()
		if err != nil {
			return err
		}
		s.SchemaHash = hash
	}
	
	if s.RegisteredAt.IsZero() {
		s.RegisteredAt = time.Now()
	}
	
	return nil
}

// CalculateHash generates SHA-256 hash of the OpenAPI spec
func (s *SchemaVersion) CalculateHash() (string, error) {
	data, err := json.Marshal(s.OpenAPISpec)
	if err != nil {
		return "", err
	}
	
	hash := sha256.Sum256(data)
	return fmt.Sprintf("%x", hash), nil
}

// GetFullVersion returns service@version identifier
func (s *SchemaVersion) GetFullVersion() string {
	return fmt.Sprintf("%s@%s", s.ServiceName, s.Version)
}
