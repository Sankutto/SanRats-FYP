package models

import (
	"database/sql/driver"
	"encoding/json"
	"time"

	"github.com/google/uuid"
)

// ============================================================================
// SIMPLIFIED SCHEMA MODELS - 10 Core Tables (All Features Included)
// All timestamps are stored and handled in UTC
// NOTE: These models use the simplified schema (scripts/simplified_schema.sql)
// They are prefixed with "Simple" to avoid conflicts with legacy models
// ============================================================================

// JSONBArray represents a JSONB array field
type JSONBArray []string

func (j JSONBArray) Value() (driver.Value, error) {
	if j == nil {
		return json.Marshal([]string{})
	}
	return json.Marshal(j)
}

func (j *JSONBArray) Scan(value interface{}) error {
	if value == nil {
		*j = []string{}
		return nil
	}
	bytes, ok := value.([]byte)
	if !ok {
		return nil
	}
	return json.Unmarshal(bytes, j)
}

// SimpleTenant represents a tenant with all features
type SimpleTenant struct {
	ID         uuid.UUID `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	TenantID   string    `gorm:"type:varchar(255);unique;not null" json:"tenant_id"`
	Name       string    `gorm:"type:varchar(255);not null" json:"name"`
	Tier       string    `gorm:"type:varchar(50);not null;default:'basic'" json:"tier"`
	Status     string    `gorm:"type:varchar(50);not null;default:'active'" json:"status"`
	
	// Feature flags
	HasCustomizations bool `gorm:"default:false" json:"has_customizations"`
	
	// Rate limiting
	RateLimitPerMinute int `gorm:"default:60" json:"rate_limit_per_minute"`
	RateLimitPerHour   int `gorm:"default:1000" json:"rate_limit_per_hour"`
	BurstLimit         int `gorm:"default:10" json:"burst_limit"`
	
	// Circuit breaker
	CircuitBreakerEnabled        bool `gorm:"default:false" json:"circuit_breaker_enabled"`
	CircuitBreakerThreshold      int  `gorm:"default:5" json:"circuit_breaker_threshold"`
	CircuitBreakerTimeoutSeconds int  `gorm:"default:30" json:"circuit_breaker_timeout_seconds"`
	
	// Caching
	CacheEnabled    bool `gorm:"default:true" json:"cache_enabled"`
	CacheTTLSeconds int  `gorm:"default:300" json:"cache_ttl_seconds"`
	
	// Routes
	AllowedRoutes JSONBArray         `gorm:"type:jsonb;default:'[\"*\"]'" json:"allowed_routes"`
	BlockedRoutes JSONBArray         `gorm:"type:jsonb;default:'[]'" json:"blocked_routes"`
	
	// Extensions
	EnabledExtensions JSONBArray             `gorm:"type:jsonb;default:'[]'" json:"enabled_extensions"`
	Config            map[string]interface{} `gorm:"type:jsonb;default:'{}'" json:"config"`
	
	// Metadata (UTC)
	CreatedAt time.Time `gorm:"default:timezone('UTC', now())" json:"created_at"`
	UpdatedAt time.Time `gorm:"default:timezone('UTC', now())" json:"updated_at"`
	CreatedBy string    `json:"created_by,omitempty"`
	UpdatedBy string    `json:"updated_by,omitempty"`
}

func (SimpleTenant) TableName() string {
	return "tenants"
}

// SimpleBackend represents a backend service with version support
type SimpleBackend struct {
	ID         uuid.UUID `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	Name       string    `gorm:"type:varchar(255);not null" json:"name"`
	BaseURL    string    `gorm:"type:varchar(500);not null" json:"base_url"`
	
	// Version information
	CurrentVersion     string     `gorm:"type:varchar(50)" json:"current_version"`
	SupportedVersions  JSONBArray `gorm:"type:jsonb;default:'[]'" json:"supported_versions"`
	DeprecatedVersions JSONBArray `gorm:"type:jsonb;default:'[]'" json:"deprecated_versions"`
	
	// Health and timeout
	HealthCheckPath            string `gorm:"type:varchar(255);default:'/health'" json:"health_check_path"`
	HealthCheckIntervalSeconds int    `gorm:"default:30" json:"health_check_interval_seconds"`
	TimeoutMs                  int    `gorm:"default:30000" json:"timeout_ms"`
	
	// Circuit breaker
	MaxRetries   int `gorm:"default:3" json:"max_retries"`
	RetryDelayMs int `gorm:"default:1000" json:"retry_delay_ms"`
	
	// Status
	Enabled         bool       `gorm:"default:true" json:"enabled"`
	HealthStatus    string     `gorm:"type:varchar(50);default:'unknown'" json:"health_status"`
	LastHealthCheck *time.Time `json:"last_health_check,omitempty"`
	
	// Metadata (UTC)
	CreatedAt time.Time `gorm:"default:timezone('UTC', now())" json:"created_at"`
	UpdatedAt time.Time `gorm:"default:timezone('UTC', now())" json:"updated_at"`
}

func (SimpleBackend) TableName() string {
	return "backends"
}

// SimpleRoute represents a route configuration with version and policy support
type SimpleRoute struct {
	ID       uuid.UUID `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	TenantID string    `gorm:"type:varchar(255);not null" json:"tenant_id"`
	
	// Route matching
	PathPattern string   `gorm:"type:varchar(500);not null" json:"path_pattern"`
	Methods     []string `gorm:"type:text[];default:'{GET}'" json:"methods"`
	Priority    int      `gorm:"default:0" json:"priority"`
	
	// Backend routing
	BackendID   uuid.UUID `gorm:"type:uuid" json:"backend_id"`
	BackendPath string    `gorm:"type:varchar(500)" json:"backend_path"`
	
	// Version requirements
	MinVersion      string `gorm:"type:varchar(50)" json:"min_version,omitempty"`
	MaxVersion      string `gorm:"type:varchar(50)" json:"max_version,omitempty"`
	RequiredVersion string `gorm:"type:varchar(50)" json:"required_version,omitempty"`
	
	// Access control
	Enabled      bool       `gorm:"default:true" json:"enabled"`
	RequireAuth  bool       `gorm:"default:true" json:"require_auth"`
	AllowedRoles JSONBArray `gorm:"type:jsonb;default:'[]'" json:"allowed_roles"`
	
	// Rate limiting
	CustomRateLimit *int `json:"custom_rate_limit,omitempty"`
	
	// Transformations
	RequestTransform  map[string]interface{} `gorm:"type:jsonb;default:'{}'" json:"request_transform,omitempty"`
	ResponseTransform map[string]interface{} `gorm:"type:jsonb;default:'{}'" json:"response_transform,omitempty"`
	
	// Policy
	PolicyEnabled bool                     `gorm:"default:false" json:"policy_enabled"`
	PolicyRules   []map[string]interface{} `gorm:"type:jsonb;default:'[]'" json:"policy_rules,omitempty"`
	
	// Metadata (UTC)
	CreatedAt time.Time `gorm:"default:timezone('UTC', now())" json:"created_at"`
	UpdatedAt time.Time `gorm:"default:timezone('UTC', now())" json:"updated_at"`
	CreatedBy string    `json:"created_by,omitempty"`
	
	// Relationships
	Backend *SimpleBackend `gorm:"foreignKey:BackendID" json:"backend,omitempty"`
}

func (SimpleRoute) TableName() string {
	return "routes"
}

// SimpleCustomization represents a tenant customization with version binding
type SimpleCustomization struct {
	ID              uuid.UUID `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	TenantID        string    `gorm:"type:varchar(255);not null" json:"tenant_id"`
	CustomizationID string    `gorm:"type:varchar(255);not null" json:"customization_id"`
	Name            string    `gorm:"type:varchar(255);not null" json:"name"`
	Description     string    `gorm:"type:text" json:"description,omitempty"`
	ServiceName     string    `gorm:"type:varchar(255)" json:"service_name,omitempty"`
	
	// Version binding
	CompatibleVersions     JSONBArray `gorm:"type:jsonb;default:'[]'" json:"compatible_versions"`
	RequiredBackendVersion string     `gorm:"type:varchar(50)" json:"required_backend_version,omitempty"`
	
	// Configuration
	Config     map[string]interface{} `gorm:"type:jsonb;default:'{}'" json:"config"`
	Extensions JSONBArray             `gorm:"type:jsonb;default:'[]'" json:"extensions"`
	
	// Status and approval
	Enabled        bool       `gorm:"default:true" json:"enabled"`
	ApprovalStatus string     `gorm:"type:varchar(50);default:'pending'" json:"approval_status"`
	ApprovedBy     string     `json:"approved_by,omitempty"`
	ApprovedAt     *time.Time `json:"approved_at,omitempty"`
	
	// Policy
	PolicyTemplateID uuid.UUID              `gorm:"type:uuid" json:"policy_template_id,omitempty"`
	PolicyConfig     map[string]interface{} `gorm:"type:jsonb;default:'{}'" json:"policy_config,omitempty"`
	
	// Metadata (UTC)
	CreatedAt time.Time `gorm:"default:timezone('UTC', now())" json:"created_at"`
	UpdatedAt time.Time `gorm:"default:timezone('UTC', now())" json:"updated_at"`
	CreatedBy string    `json:"created_by,omitempty"`
}

func (SimpleCustomization) TableName() string {
	return "customizations"
}

// SimpleRequestLog represents a unified log entry (always UTC)
type SimpleRequestLog struct {
	ID              uuid.UUID `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	RequestID       string    `gorm:"type:varchar(255);not null" json:"request_id"`
	TenantID        string    `gorm:"type:varchar(255)" json:"tenant_id,omitempty"`
	CustomizationID string    `gorm:"type:varchar(255)" json:"customization_id,omitempty"`
	
	// Request details
	Method     string `gorm:"type:varchar(10)" json:"method,omitempty"`
	Path       string `gorm:"type:varchar(500)" json:"path,omitempty"`
	StatusCode int    `json:"status_code,omitempty"`
	
	// Performance
	LatencyMs        int `json:"latency_ms,omitempty"`
	BackendLatencyMs int `json:"backend_latency_ms,omitempty"`
	
	// Version
	ClientVersion  string `gorm:"type:varchar(50)" json:"client_version,omitempty"`
	BackendVersion string `gorm:"type:varchar(50)" json:"backend_version,omitempty"`
	
	// Tracking
	LogType  string `gorm:"type:varchar(50);default:'request'" json:"log_type"`
	Severity string `gorm:"type:varchar(20);default:'info'" json:"severity"`
	Message  string `gorm:"type:text" json:"message,omitempty"`
	
	// Client info
	ClientIP  string `gorm:"type:varchar(45)" json:"client_ip,omitempty"`
	UserAgent string `gorm:"type:text" json:"user_agent,omitempty"`
	UserID    string `gorm:"type:varchar(255)" json:"user_id,omitempty"`
	
	// Metadata
	Metadata map[string]interface{} `gorm:"type:jsonb;default:'{}'" json:"metadata,omitempty"`
	
	// Timestamp (UTC)
	CreatedAt time.Time `gorm:"default:timezone('UTC', now())" json:"created_at"`
}

func (SimpleRequestLog) TableName() string {
	return "request_logs"
}

// SimplePolicyTemplate represents an OPA policy template
type SimplePolicyTemplate struct {
	ID          uuid.UUID `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	Name        string    `gorm:"type:varchar(255);unique;not null" json:"name"`
	Description string    `gorm:"type:text" json:"description,omitempty"`
	Category    string    `gorm:"type:varchar(100)" json:"category,omitempty"`
	Version     string    `gorm:"type:varchar(50);not null" json:"version"`
	
	// Policy code
	RegoCode      string                 `gorm:"type:text;not null" json:"rego_code"`
	Variables     []string               `gorm:"type:text[];default:'{}'" json:"variables"`
	DefaultConfig map[string]interface{} `gorm:"type:jsonb;default:'{}'" json:"default_config"`
	
	// Status
	Enabled bool `gorm:"default:true" json:"enabled"`
	
	// Metadata (UTC)
	CreatedAt time.Time `gorm:"default:timezone('UTC', now())" json:"created_at"`
	UpdatedAt time.Time `gorm:"default:timezone('UTC', now())" json:"updated_at"`
	CreatedBy string    `json:"created_by,omitempty"`
}

func (SimplePolicyTemplate) TableName() string {
	return "policy_templates"
}

// SimplePolicyBinding represents a tenant-specific policy binding
type SimplePolicyBinding struct {
	ID         uuid.UUID `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	TenantID   string    `gorm:"type:varchar(255);not null" json:"tenant_id"`
	TemplateID uuid.UUID `gorm:"type:uuid;not null" json:"template_id"`
	
	// Configuration
	Config          map[string]interface{} `gorm:"type:jsonb;default:'{}'" json:"config"`
	Priority        int                    `gorm:"default:0" json:"priority"`
	Scope           string                 `gorm:"type:varchar(100);default:'global'" json:"scope"`
	GeneratedPolicy string                 `gorm:"type:text" json:"generated_policy,omitempty"`
	
	// Status
	Enabled         bool       `gorm:"default:true" json:"enabled"`
	LastGeneratedAt *time.Time `json:"last_generated_at,omitempty"`
	
	// Metadata (UTC)
	CreatedAt time.Time `gorm:"default:timezone('UTC', now())" json:"created_at"`
	UpdatedAt time.Time `gorm:"default:timezone('UTC', now())" json:"updated_at"`
	
	// Relationships
	Template *SimplePolicyTemplate `gorm:"foreignKey:TemplateID" json:"template,omitempty"`
}

func (SimplePolicyBinding) TableName() string {
	return "policy_bindings"
}

// SimplePolicyViolation represents a policy violation event
type SimplePolicyViolation struct {
	ID        uuid.UUID `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	TenantID  string    `gorm:"type:varchar(255);not null" json:"tenant_id"`
	BindingID uuid.UUID `gorm:"type:uuid;not null" json:"binding_id"`
	RequestID string    `gorm:"type:varchar(255)" json:"request_id,omitempty"`
	
	// Violation details
	ViolationType string                 `gorm:"type:varchar(100);not null" json:"violation_type"`
	Severity      string                 `gorm:"type:varchar(20);default:'medium'" json:"severity"`
	Message       string                 `gorm:"type:text" json:"message,omitempty"`
	Details       map[string]interface{} `gorm:"type:jsonb;default:'{}'" json:"details,omitempty"`
	
	// Resolution
	Resolved   bool       `gorm:"default:false" json:"resolved"`
	ResolvedAt *time.Time `json:"resolved_at,omitempty"`
	ResolvedBy string     `json:"resolved_by,omitempty"`
	
	// Timestamp (UTC)
	CreatedAt time.Time `gorm:"default:timezone('UTC', now())" json:"created_at"`
	
	// Relationships
	Binding *SimplePolicyBinding `gorm:"foreignKey:BindingID" json:"binding,omitempty"`
}

func (SimplePolicyViolation) TableName() string {
	return "policy_violations"
}

// SimpleBreakingChange represents an API breaking change
type SimpleBreakingChange struct {
	ID          uuid.UUID `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	ServiceName string    `gorm:"type:varchar(255);not null" json:"service_name"`
	
	// Version info
	FromVersion string `gorm:"type:varchar(50);not null" json:"from_version"`
	ToVersion   string `gorm:"type:varchar(50);not null" json:"to_version"`
	
	// Change details
	ChangeType    string                 `gorm:"type:varchar(100);not null" json:"change_type"`
	Severity      string                 `gorm:"type:varchar(20);default:'medium'" json:"severity"`
	Description   string                 `gorm:"type:text" json:"description,omitempty"`
	ImpactLevel   string                 `gorm:"type:varchar(20);default:'medium'" json:"impact_level"`
	AffectedPaths JSONBArray             `gorm:"type:jsonb;default:'[]'" json:"affected_paths"`
	
	// Guidance
	MigrationGuide string                 `gorm:"type:text" json:"migration_guide,omitempty"`
	Metadata       map[string]interface{} `gorm:"type:jsonb;default:'{}'" json:"metadata,omitempty"`
	
	// Timestamp (UTC)
	DetectedAt time.Time `gorm:"default:timezone('UTC', now())" json:"detected_at"`
	CreatedBy  string    `json:"created_by,omitempty"`
}

func (SimpleBreakingChange) TableName() string {
	return "breaking_changes"
}

// SimpleVersionCompatibility represents version compatibility information
type SimpleVersionCompatibility struct {
	ID            uuid.UUID `gorm:"type:uuid;primary_key;default:gen_random_uuid()" json:"id"`
	ClientVersion string    `gorm:"type:varchar(50);not null" json:"client_version"`
	ServerVersion string    `gorm:"type:varchar(50);not null" json:"server_version"`
	ServiceName   string    `gorm:"type:varchar(255);not null" json:"service_name"`
	
	// Compatibility
	IsCompatible       bool       `gorm:"default:true" json:"is_compatible"`
	CompatibilityScore int        `gorm:"default:100" json:"compatibility_score"`
	BreakingChanges    JSONBArray `gorm:"type:jsonb;default:'[]'" json:"breaking_changes"`
	
	// Recommendations
	UpgradeRecommended bool   `gorm:"default:false" json:"upgrade_recommended"`
	UpgradeMessage     string `gorm:"type:text" json:"upgrade_message,omitempty"`
	
	// Metadata
	LastCheckedAt time.Time              `gorm:"default:timezone('UTC', now())" json:"last_checked_at"`
	Metadata      map[string]interface{} `gorm:"type:jsonb;default:'{}'" json:"metadata,omitempty"`
}

func (SimpleVersionCompatibility) TableName() string {
	return "version_compatibility"
}

// ============================================================================
// HELPER METHODS
// ============================================================================

// HasCustomizationsEnabled checks if tenant has customizations enabled
func (t *SimpleTenant) HasCustomizationsEnabled() bool {
	return t.HasCustomizations
}

// IsApproved checks if customization is approved
func (c *SimpleCustomization) IsApproved() bool {
	return c.ApprovalStatus == "approved"
}

// IsHealthy checks if backend is healthy
func (b *SimpleBackend) IsHealthy() bool {
	return b.HealthStatus == "healthy"
}

// IsRateLimitExceeded checks if rate limit is exceeded
func (t *SimpleTenant) IsRateLimitExceeded(requestsThisMinute, requestsThisHour int) bool {
	return requestsThisMinute > t.RateLimitPerMinute || requestsThisHour > t.RateLimitPerHour
}

// ShouldTriggerCircuitBreaker checks if circuit breaker should be triggered
func (t *SimpleTenant) ShouldTriggerCircuitBreaker(failureCount int) bool {
	return t.CircuitBreakerEnabled && failureCount >= t.CircuitBreakerThreshold
}
