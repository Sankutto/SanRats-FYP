package models

import (
	"time"

	"github.com/google/uuid"
	"gorm.io/gorm"
)

type Tenant struct {
	ID        uuid.UUID              `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	Name      string                 `gorm:"type:varchar(255);not null" json:"name"`
	Subdomain string                 `gorm:"type:varchar(100);uniqueIndex;not null" json:"subdomain"`
	Status    string                 `gorm:"type:varchar(20);default:'ACTIVE'" json:"status"`
	Config    map[string]interface{} `gorm:"type:jsonb" json:"config"`
	CreatedAt time.Time              `json:"created_at"`
	UpdatedAt time.Time              `json:"updated_at"`
	DeletedAt gorm.DeletedAt         `gorm:"index" json:"-"`
}

func (Tenant) TableName() string {
	return "tenants"
}
