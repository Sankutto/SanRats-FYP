package resolution

import (
	"fmt"
	"strings"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/pkg/logger"

	"gorm.io/gorm"
)

// BackendSelector handles version-aware backend selection
type BackendSelector struct {
	db *gorm.DB
}

// NewBackendSelector creates a new backend selector
func NewBackendSelector(db *gorm.DB) *BackendSelector {
	return &BackendSelector{db: db}
}

// SelectBackend finds compatible backends for the requested version
func (bs *BackendSelector) SelectBackend(route *models.Route, versionInfo *models.VersionInfo) ([]models.Backend, error) {
	if route == nil || versionInfo == nil {
		return nil, fmt.Errorf("route and version info are required")
	}

	// Load all active backends for this route
	var backends []models.Backend
	if err := bs.db.Where("route_id = ? AND is_active = ? AND is_healthy = ?",
		route.ID, true, true).
		Find(&backends).Error; err != nil {
		return nil, fmt.Errorf("failed to load backends: %w", err)
	}

	if len(backends) == 0 {
		return nil, fmt.Errorf("no active healthy backends found for route %s", route.ID)
	}

	// Filter backends by version compatibility
	compatibleBackends := bs.filterByVersion(backends, versionInfo)
	
	if len(compatibleBackends) == 0 {
		logger.Warn("No version-compatible backends found, falling back to all backends",
			"route_id", route.ID,
			"version", versionInfo.Version,
		)
		// Fallback to all healthy backends if no version match
		compatibleBackends = backends
	}

	// Further filter by feature requirements
	if len(versionInfo.Features) > 0 {
		compatibleBackends = bs.filterByFeatures(compatibleBackends, versionInfo.Features)
	}

	if len(compatibleBackends) == 0 {
		return nil, fmt.Errorf("no backends match version %s with required features %v",
			versionInfo.Version, versionInfo.Features)
	}

	logger.Debug("Selected compatible backends",
		"count", len(compatibleBackends),
		"version", versionInfo.Version,
		"total_backends", len(backends),
	)

	return compatibleBackends, nil
}

// filterByVersion filters backends that support the requested API version
func (bs *BackendSelector) filterByVersion(backends []models.Backend, versionInfo *models.VersionInfo) []models.Backend {
	var compatible []models.Backend

	for _, backend := range backends {
		if bs.isVersionCompatible(backend, versionInfo.Version) {
			compatible = append(compatible, backend)
		}
	}

	return compatible
}

// isVersionCompatible checks if backend supports the requested version
func (bs *BackendSelector) isVersionCompatible(backend models.Backend, requestedVersion string) bool {
	// Check if backend URL contains version information
	// Format: http://service-v2.example.com or http://service.example.com/v2
	
	backendURL := strings.ToLower(backend.URL)
	requestedVersion = strings.ToLower(requestedVersion)

	// Check URL path: http://service.com/v2/api
	if strings.Contains(backendURL, "/"+requestedVersion+"/") ||
		strings.HasSuffix(backendURL, "/"+requestedVersion) {
		return true
	}

	// Check subdomain: http://v2-service.com or http://service-v2.com
	if strings.Contains(backendURL, requestedVersion+"-") ||
		strings.Contains(backendURL, "-"+requestedVersion) {
		return true
	}

	// If backend has no version in URL, assume it supports v1 (default)
	if requestedVersion == "v1" && !containsAnyVersion(backendURL) {
		return true
	}

	// TODO: In future, check backend metadata/tags for explicit version support
	// This would require extending the Backend model with a supported_versions field

	return false
}

// filterByFeatures filters backends that support required features
func (bs *BackendSelector) filterByFeatures(backends []models.Backend, requiredFeatures []string) []models.Backend {
	if len(requiredFeatures) == 0 {
		return backends
	}

	// TODO: Implement feature matching based on backend metadata
	// For now, return all backends (no feature filtering)
	// This would require extending the Backend model with a features field

	return backends
}

// containsAnyVersion checks if URL contains any version identifier
func containsAnyVersion(url string) bool {
	versionPatterns := []string{"v1", "v2", "v3", "v4", "v5"}
	for _, pattern := range versionPatterns {
		if strings.Contains(url, pattern) {
			return true
		}
	}
	return false
}

// ScoreBackend calculates a preference score for backend selection
// Higher score = more preferred
func (bs *BackendSelector) ScoreBackend(backend models.Backend, versionInfo *models.VersionInfo) int {
	score := 0

	// Prefer exact version match
	if bs.isVersionCompatible(backend, versionInfo.Version) {
		score += 100
	}

	// Prefer healthy backends (already filtered, but for completeness)
	if backend.IsHealthy {
		score += 50
	}

	// Prefer backends with lower active connections
	if backend.ActiveConnections == 0 {
		score += 25
	} else if backend.ActiveConnections < 10 {
		score += 10
	}

	// Consider backend weight
	score += backend.Weight

	// Penalize backends with high failure rate
	if backend.TotalRequests > 0 {
		failureRate := float64(backend.FailedRequests) / float64(backend.TotalRequests)
		if failureRate > 0.1 { // More than 10% failure
			score -= 20
		}
	}

	return score
}

// RankBackends sorts backends by preference score
func (bs *BackendSelector) RankBackends(backends []models.Backend, versionInfo *models.VersionInfo) []models.Backend {
	// Create a copy to avoid modifying original slice
	ranked := make([]models.Backend, len(backends))
	copy(ranked, backends)

	// Simple bubble sort by score (sufficient for small lists)
	for i := 0; i < len(ranked); i++ {
		for j := i + 1; j < len(ranked); j++ {
			scoreI := bs.ScoreBackend(ranked[i], versionInfo)
			scoreJ := bs.ScoreBackend(ranked[j], versionInfo)
			
			if scoreJ > scoreI {
				ranked[i], ranked[j] = ranked[j], ranked[i]
			}
		}
	}

	return ranked
}
