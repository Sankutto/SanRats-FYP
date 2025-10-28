package models

import (
    "time"

    "github.com/google/uuid"
    "gorm.io/gorm"
)

type ExtensionPoint struct {
    ID             uuid.UUID              `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
    Key            string                 `gorm:"type:varchar(255);uniqueIndex;not null" json:"key"`
    Name           string                 `gorm:"type:varchar(255);not null" json:"name"`
    Description    string                 `gorm:"type:text" json:"description"`
    Module         string                 `gorm:"type:varchar(100);not null" json:"module"`
    ContractSchema map[string]interface{} `gorm:"type:jsonb;not null" json:"contract_schema"`
    InputSchema    map[string]interface{} `gorm:"type:jsonb;not null" json:"input_schema"`
    OutputSchema   map[string]interface{} `gorm:"type:jsonb;not null" json:"output_schema"`
    Version        string                 `gorm:"type:varchar(20);not null" json:"version"`
    IsActive       bool                   `gorm:"default:true" json:"is_active"`
    CreatedAt      time.Time              `json:"created_at"`
    UpdatedAt      time.Time              `json:"updated_at"`
    DeletedAt      gorm.DeletedAt         `gorm:"index" json:"-"`
}

func (ExtensionPoint) TableName() string {
    return "extension_points"
}
