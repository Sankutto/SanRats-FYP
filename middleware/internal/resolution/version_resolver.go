package resolution

import (
	"context"
	"net/http"
	"regexp"
	"strings"

	"sanrats-middleware/internal/models"

	"go.uber.org/zap"
	"gorm.io/gorm"
)

// VersionResolver resolves API versions from multiple sources
type VersionResolver struct {
	db     *gorm.DB
	logger *zap.Logger
}

// NewVersionResolver creates a new version resolver
func NewVersionResolver(db *gorm.DB, logger *zap.Logger) *VersionResolver {
	return &VersionResolver{
		db:     db,
		logger: logger,
	}
}

// VersionResolutionResult contains the resolved version information
type VersionResolutionResult struct {
	APIVersion   string
	Source       string // "url", "header", "tenant_config", "default"
	TenantConfig *models.TenantVersionConfig
}

// ResolveVersion resolves the API version using precedence: URL > Header > Tenant Config > Default
func (r *VersionResolver) ResolveVersion(ctx context.Context, req *http.Request, tenantID string) (*VersionResolutionResult, error) {
	// 1. Try URL-based version (highest priority)
	if version := r.extractVersionFromURL(req.URL.Path); version != "" {
		r.logger.Debug("Version resolved from URL",
			zap.String("version", version),
			zap.String("path", req.URL.Path))
		return &VersionResolutionResult{
			APIVersion: version,
			Source:     "url",
		}, nil
	}

	// 2. Try Accept-Version header
	if version := req.Header.Get("Accept-Version"); version != "" {
		normalized := r.NormalizeVersion(version)
		r.logger.Debug("Version resolved from Accept-Version header",
			zap.String("version", normalized))
		return &VersionResolutionResult{
			APIVersion: normalized,
			Source:     "header",
		}, nil
	}

	// 3. Try X-API-Version header
	if version := req.Header.Get("X-API-Version"); version != "" {
		normalized := r.NormalizeVersion(version)
		r.logger.Debug("Version resolved from X-API-Version header",
			zap.String("version", normalized))
		return &VersionResolutionResult{
			APIVersion: normalized,
			Source:     "header",
		}, nil
	}

	// 4. Try tenant config (if tenant ID provided)
	if tenantID != "" {
		var config models.TenantVersionConfig
		err := r.db.WithContext(ctx).
			Where("tenant_id = ?", tenantID).
			First(&config).Error

		if err == nil {
			r.logger.Debug("Version resolved from tenant config",
				zap.String("tenant_id", tenantID),
				zap.String("version", config.PreferredAPIVersion))
			return &VersionResolutionResult{
				APIVersion:   config.PreferredAPIVersion,
				Source:       "tenant_config",
				TenantConfig: &config,
			}, nil
		}

		if err != gorm.ErrRecordNotFound {
			r.logger.Warn("Failed to fetch tenant config", zap.Error(err))
		}
	}

	// 5. Default version
	r.logger.Debug("Using default version",
		zap.String("version", "v1"))
	return &VersionResolutionResult{
		APIVersion: "v1",
		Source:     "default",
	}, nil
}

// extractVersionFromURL extracts version from URL path
// Supports patterns like: /api/v2/users, /v2/users, /api/v2.0/users
func (r *VersionResolver) extractVersionFromURL(path string) string {
	// Pattern: /v{number} or /v{number}.{number} or /v{number}.{number}.{number}
	versionPattern := regexp.MustCompile(`/v(\d+(?:\.\d+)?(?:\.\d+)?)(?:/|$)`)
	matches := versionPattern.FindStringSubmatch(path)
	
	if len(matches) > 1 {
		return "v" + matches[1]
	}
	
	return ""
}

// NormalizeVersion normalizes version strings to a standard format
func (r *VersionResolver) NormalizeVersion(version string) string {
	// Handle empty string
	if version == "" {
		return ""
	}
	
	// Remove 'v' prefix if present
	version = strings.TrimPrefix(version, "v")
	
	// Handle edge case where input was just "v"
	if version == "" {
		return ""
	}
	
	// For versions like "2" -> "v2", "2.0" -> "v2.0", "2.0.0" -> "v2.0.0"
	return "v" + version
}

// GetFallbackVersion returns the fallback version for a tenant
func (r *VersionResolver) GetFallbackVersion(ctx context.Context, tenantID string) (string, error) {
	var config models.TenantVersionConfig
	err := r.db.WithContext(ctx).
		Where("tenant_id = ?", tenantID).
		First(&config).Error

	if err != nil {
		if err == gorm.ErrRecordNotFound {
			return "v1", nil // Default fallback
		}
		return "", err
	}

	if config.FallbackAPIVersion != "" {
		return config.FallbackAPIVersion, nil
	}

	return "v1", nil
}

// IsVersionCompatible checks if a version is compatible with a list of supported versions
func (r *VersionResolver) IsVersionCompatible(requestedVersion string, supportedVersions []string) bool {
	requestedVersion = r.NormalizeVersion(requestedVersion)
	
	for _, supported := range supportedVersions {
		supported = r.NormalizeVersion(supported)
		if requestedVersion == supported {
			return true
		}
	}
	
	return false
}
