package resolution

import (
	"fmt"
	"regexp"
	"strings"
	"time"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/pkg/cache"
	"sanrats-middleware/pkg/logger"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"gorm.io/gorm"
)

var (
	// Regex patterns for version extraction
	urlVersionPattern    = regexp.MustCompile(`^/api/(v\d+(?:\.\d+)?(?:\.\d+)?)(/.*)?$`)
	semverPattern        = regexp.MustCompile(`^v?(\d+)(?:\.(\d+))?(?:\.(\d+))?$`)
)

// VersionResolver handles API version negotiation
type VersionResolver struct {
	db    *gorm.DB
	cache *cache.RedisClient
}

// NewVersionResolver creates a new version resolver
func NewVersionResolver(db *gorm.DB, cache *cache.RedisClient) *VersionResolver {
	return &VersionResolver{
		db:    db,
		cache: cache,
	}
}

// ResolveVersion implements multi-source version resolution with precedence:
// 1. URL-based (/api/v2/users)
// 2. Accept-Version header
// 3. X-API-Version header
// 4. Tenant configuration
// 5. Default (v1)
func (vr *VersionResolver) ResolveVersion(c *gin.Context, tenantID uuid.UUID) (*models.VersionInfo, error) {
	// 1. Check URL-based version
	if version, found := vr.extractVersionFromURL(c.Request.URL.Path); found {
		logger.Debug("Version resolved from URL", "version", version, "path", c.Request.URL.Path)
		return vr.buildVersionInfo(version, models.VersionSourceURL, tenantID)
	}

	// 2. Check Accept-Version header
	if version := c.GetHeader("Accept-Version"); version != "" {
		logger.Debug("Version resolved from Accept-Version header", "version", version)
		return vr.buildVersionInfo(version, models.VersionSourceAcceptHeader, tenantID)
	}

	// 3. Check X-API-Version header
	if version := c.GetHeader("X-API-Version"); version != "" {
		logger.Debug("Version resolved from X-API-Version header", "version", version)
		return vr.buildVersionInfo(version, models.VersionSourceAPIHeader, tenantID)
	}

	// 4. Check tenant configuration
	tenantVersion, err := vr.getTenantVersionConfig(tenantID)
	if err == nil && tenantVersion != nil && tenantVersion.PreferredAPIVersion != "" {
		logger.Debug("Version resolved from tenant config",
			"version", tenantVersion.PreferredAPIVersion,
			"tenant_id", tenantID,
		)
		return vr.buildVersionInfo(tenantVersion.PreferredAPIVersion, models.VersionSourceTenant, tenantID)
	}

	// 5. Default to v1
	logger.Debug("Version resolved to default", "version", "v1")
	return vr.buildVersionInfo("v1", models.VersionSourceDefault, tenantID)
}

// extractVersionFromURL extracts version from URL path like /api/v2/users
func (vr *VersionResolver) extractVersionFromURL(path string) (string, bool) {
	matches := urlVersionPattern.FindStringSubmatch(path)
	if len(matches) >= 2 {
		return matches[1], true
	}
	return "", false
}

// GetCleanPath removes version prefix from URL path
// Example: /api/v2/users -> /api/users
func (vr *VersionResolver) GetCleanPath(path string) string {
	matches := urlVersionPattern.FindStringSubmatch(path)
	if len(matches) >= 3 && matches[2] != "" {
		return "/api" + matches[2]
	}
	return path
}

// buildVersionInfo parses version string and creates VersionInfo
func (vr *VersionResolver) buildVersionInfo(version string, source models.VersionSource, tenantID uuid.UUID) (*models.VersionInfo, error) {
	// Normalize version (ensure it starts with 'v')
	if !strings.HasPrefix(version, "v") {
		version = "v" + version
	}

	// Parse semantic version
	matches := semverPattern.FindStringSubmatch(version)
	if len(matches) < 2 {
		return nil, fmt.Errorf("invalid version format: %s", version)
	}

	major := matches[1]
	minor := "0"
	patch := "0"

	if len(matches) >= 3 && matches[2] != "" {
		minor = matches[2]
	}
	if len(matches) >= 4 && matches[3] != "" {
		patch = matches[3]
	}

	majorVersion := "v" + major
	
	// Get tenant features if source is tenant config
	features := []string{}
	if source == models.VersionSourceTenant {
		if config, err := vr.getTenantVersionConfig(tenantID); err == nil && config != nil {
			features = config.EnabledFeatures
		}
	}

	versionInfo := &models.VersionInfo{
		Version:      majorVersion, // Use major version for routing (v2)
		MajorVersion: major,
		MinorVersion: minor,
		PatchVersion: patch,
		Source:       source,
		IsDeprecated: vr.isDeprecatedVersion(majorVersion),
		Features:     features,
	}

	return versionInfo, nil
}

// getTenantVersionConfig retrieves tenant version configuration from cache or DB
func (vr *VersionResolver) getTenantVersionConfig(tenantID uuid.UUID) (*models.TenantVersionConfig, error) {
	// Return nil if no database connection
	if vr.db == nil {
		return nil, nil
	}
	
	// Query database
	var config models.TenantVersionConfig
	if err := vr.db.Where("tenant_id = ? AND is_active = ?", tenantID, true).
		First(&config).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			return nil, nil // No config found, not an error
		}
		return nil, err
	}

	return &config, nil
}

// isDeprecatedVersion checks if a version is deprecated
func (vr *VersionResolver) isDeprecatedVersion(version string) bool {
	// TODO: Implement deprecation tracking in database
	// For now, hardcode that v1 is deprecated if v3+ exists
	deprecatedVersions := map[string]bool{
		// "v1": true, // Uncomment when v1 is deprecated
	}
	return deprecatedVersions[version]
}

// TrackVersionUsage records version usage statistics
func (vr *VersionResolver) TrackVersionUsage(tenantID uuid.UUID, version, serviceName string, isError bool) error {
	if vr.db == nil {
		return nil
	}

	// Find or create stats record for today
	today := getToday()
	var stats models.VersionUsageStats

	err := vr.db.Where("tenant_id = ? AND api_version = ? AND service_name = ? AND date = ?",
		tenantID, version, serviceName, today).
		First(&stats).Error

	if err == gorm.ErrRecordNotFound {
		// Create new record
		stats = models.VersionUsageStats{
			TenantID:     tenantID,
			APIVersion:   version,
			ServiceName:  serviceName,
			RequestCount: 1,
			ErrorCount:   0,
			Date:         today,
		}
		if isError {
			stats.ErrorCount = 1
		}
		return vr.db.Create(&stats).Error
	} else if err != nil {
		return err
	}

	// Update existing record
	updates := map[string]interface{}{
		"request_count": gorm.Expr("request_count + ?", 1),
		"last_used_at":  gorm.Expr("NOW()"),
	}
	if isError {
		updates["error_count"] = gorm.Expr("error_count + ?", 1)
	}

	return vr.db.Model(&stats).Updates(updates).Error
}

// getToday returns today's date at midnight
func getToday() time.Time {
	now := time.Now()
	return time.Date(now.Year(), now.Month(), now.Day(), 0, 0, 0, 0, time.UTC)
}

// ValidateVersionFormat checks if version string is valid
func ValidateVersionFormat(version string) bool {
	return semverPattern.MatchString(version)
}

// CompareVersions compares two semantic versions
// Returns: -1 if v1 < v2, 0 if v1 == v2, 1 if v1 > v2
func CompareVersions(v1, v2 string) int {
	// Normalize versions
	v1 = strings.TrimPrefix(v1, "v")
	v2 = strings.TrimPrefix(v2, "v")

	parts1 := strings.Split(v1, ".")
	parts2 := strings.Split(v2, ".")

	maxLen := len(parts1)
	if len(parts2) > maxLen {
		maxLen = len(parts2)
	}

	for i := 0; i < maxLen; i++ {
		p1 := 0
		p2 := 0

		if i < len(parts1) {
			fmt.Sscanf(parts1[i], "%d", &p1)
		}
		if i < len(parts2) {
			fmt.Sscanf(parts2[i], "%d", &p2)
		}

		if p1 < p2 {
			return -1
		}
		if p1 > p2 {
			return 1
		}
	}

	return 0
}
