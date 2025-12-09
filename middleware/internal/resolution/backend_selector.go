package resolution

import (
	"context"
	"fmt"

	"sanrats-middleware/internal/models"

	"go.uber.org/zap"
	"gorm.io/gorm"
)

// BackendSelector selects backends based on version compatibility
type BackendSelector struct {
	db       *gorm.DB
	resolver *VersionResolver
	logger   *zap.Logger
}

// NewBackendSelector creates a new backend selector
func NewBackendSelector(db *gorm.DB, resolver *VersionResolver, logger *zap.Logger) *BackendSelector {
	return &BackendSelector{
		db:       db,
		resolver: resolver,
		logger:   logger,
	}
}

// SelectionCriteria defines criteria for backend selection
type SelectionCriteria struct {
	RouteID          string
	RequestedVersion string
	RequiredFeatures []string
	TenantID         string
}

// SelectBackend selects a compatible backend for the request
func (s *BackendSelector) SelectBackend(ctx context.Context, criteria SelectionCriteria) (*models.Backend, error) {
	// Get all active backends for the route
	var backends []models.Backend
	err := s.db.WithContext(ctx).
		Where("route_id = ? AND is_active = ? AND is_healthy = ?", criteria.RouteID, true, true).
		Find(&backends).Error

	if err != nil {
		return nil, fmt.Errorf("failed to fetch backends: %w", err)
	}

	if len(backends) == 0 {
		return nil, fmt.Errorf("no active backends found for route")
	}

	// Filter backends by version compatibility
	compatibleBackends := make([]models.Backend, 0)
	for _, backend := range backends {
		if s.isBackendCompatible(backend, criteria) {
			compatibleBackends = append(compatibleBackends, backend)
		}
	}

	if len(compatibleBackends) == 0 {
		s.logger.Warn("No version-compatible backends found",
			zap.String("route_id", criteria.RouteID),
			zap.String("requested_version", criteria.RequestedVersion),
			zap.Int("total_backends", len(backends)))
		
		return nil, fmt.Errorf("no backends compatible with version %s", criteria.RequestedVersion)
	}

	// Select backend using load balancing (simple round-robin for now)
	selected := s.selectWithLoadBalancing(compatibleBackends)

	s.logger.Debug("Backend selected",
		zap.String("backend_id", selected.ID),
		zap.String("backend_name", selected.Name),
		zap.String("api_version", selected.APIVersion),
		zap.String("requested_version", criteria.RequestedVersion))

	return &selected, nil
}

// isBackendCompatible checks if a backend is compatible with the selection criteria
func (s *BackendSelector) isBackendCompatible(backend models.Backend, criteria SelectionCriteria) bool {
	// Check version compatibility
	if backend.APIVersion == "" {
		// Legacy backend without version info - assume compatible with v1 only
		return criteria.RequestedVersion == "v1"
	}

	// Check if requested version is in compatible versions
	if !s.resolver.IsVersionCompatible(criteria.RequestedVersion, backend.CompatibleAPIVersions) {
		return false
	}

	// Check feature compatibility
	if len(criteria.RequiredFeatures) > 0 {
		backendFeatures := make(map[string]bool)
		for _, feature := range backend.SupportedFeatures {
			backendFeatures[feature] = true
		}

		for _, required := range criteria.RequiredFeatures {
			if !backendFeatures[required] {
				s.logger.Debug("Backend missing required feature",
					zap.String("backend_id", backend.ID),
					zap.String("feature", required))
				return false
			}
		}
	}

	return true
}

// selectWithLoadBalancing selects a backend using load balancing algorithm
func (s *BackendSelector) selectWithLoadBalancing(backends []models.Backend) models.Backend {
	if len(backends) == 1 {
		return backends[0]
	}

	// Simple weighted round-robin based on backend weight and active connections
	var selected models.Backend
	minLoad := float64(1000000) // High initial value

	for _, backend := range backends {
		// Calculate load: active_connections / weight
		load := float64(backend.ActiveConnections) / float64(backend.Weight)
		
		if load < minLoad {
			minLoad = load
			selected = backend
		}
	}

	return selected
}

// GetCompatibleBackends returns all backends compatible with the criteria
func (s *BackendSelector) GetCompatibleBackends(ctx context.Context, criteria SelectionCriteria) ([]models.Backend, error) {
	// Get all active backends for the route
	var backends []models.Backend
	err := s.db.WithContext(ctx).
		Where("route_id = ? AND is_active = ? AND is_healthy = ?", criteria.RouteID, true, true).
		Find(&backends).Error

	if err != nil {
		return nil, fmt.Errorf("failed to fetch backends: %w", err)
	}

	// Filter by compatibility
	compatible := make([]models.Backend, 0)
	for _, backend := range backends {
		if s.isBackendCompatible(backend, criteria) {
			compatible = append(compatible, backend)
		}
	}

	return compatible, nil
}

// CountCompatibleTenants counts how many tenants can use a specific backend
func (s *BackendSelector) CountCompatibleTenants(ctx context.Context, backendID string) (int64, error) {
	// Get backend info
	var backend models.Backend
	if err := s.db.WithContext(ctx).Where("id = ?", backendID).First(&backend).Error; err != nil {
		return 0, err
	}

	// If no compatible versions, return 0
	if len(backend.CompatibleAPIVersions) == 0 {
		return 0, nil
	}

	// Convert StringArray to []interface{} for IN clause
	compatibleVersions := make([]interface{}, len(backend.CompatibleAPIVersions))
	for i, v := range backend.CompatibleAPIVersions {
		compatibleVersions[i] = v
	}

	// Count tenants with compatible version preferences
	var count int64
	err := s.db.WithContext(ctx).
		Model(&models.TenantVersionConfig{}).
		Where("preferred_api_version IN ?", compatibleVersions).
		Count(&count).Error

	return count, err
}
