package policy

import (
	"fmt"
	"os"
	"path/filepath"
	"time"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/pkg/opa"

	"github.com/google/uuid"
	"go.uber.org/zap"
	"gorm.io/gorm"
)

// PolicyVersionService manages policy versions and lifecycle
type PolicyVersionService struct {
	db           *gorm.DB
	logger       *zap.Logger
	policyDir    string
	opaEngine    *opa.PolicyEngine
}

// NewPolicyVersionService creates a new policy version service
func NewPolicyVersionService(db *gorm.DB, logger *zap.Logger, policyDir string, opaEngine *opa.PolicyEngine) *PolicyVersionService {
	return &PolicyVersionService{
		db:        db,
		logger:    logger,
		policyDir: policyDir,
		opaEngine: opaEngine,
	}
}

// CreatePolicyVersion creates a new policy version
func (s *PolicyVersionService) CreatePolicyVersion(name, version, regoContent, author, changelog string) (*models.PolicyVersion, error) {
	s.logger.Info("Creating policy version",
		zap.String("name", name),
		zap.String("version", version),
	)

	// Check if OPA engine is available
	if s.opaEngine == nil {
		s.logger.Error("OPA engine not available")
		return nil, fmt.Errorf("OPA engine not configured")
	}

	// Validate Rego syntax
	if err := s.opaEngine.ValidateRego(regoContent); err != nil {
		s.logger.Error("Invalid Rego content", zap.Error(err))
		return nil, fmt.Errorf("invalid rego content: %w", err)
	}

	// Check for version conflicts
	var existing models.PolicyVersion
	err := s.db.Where("name = ? AND version = ?", name, version).First(&existing).Error
	if err == nil {
		return nil, fmt.Errorf("policy version %s:%s already exists", name, version)
	} else if err != gorm.ErrRecordNotFound {
		return nil, fmt.Errorf("failed to check existing policy: %w", err)
	}

	// Create new policy version
	policy := &models.PolicyVersion{
		ID:           uuid.New().String(),
		Name:         name,
		Version:      version,
		RegoContent:  regoContent,
		Author:       author,
		Changelog:    changelog,
		IsActive:     false,
		IsShadow:     false,
		CreatedAt:    time.Now(),
	}

	if err := s.db.Create(policy).Error; err != nil {
		s.logger.Error("Failed to create policy version", zap.Error(err))
		return nil, fmt.Errorf("failed to create policy: %w", err)
	}

	s.logger.Info("Policy version created successfully",
		zap.String("id", policy.ID),
		zap.String("name", name),
		zap.String("version", version),
	)

	return policy, nil
}

// GetPolicyVersion retrieves a specific policy version by ID
func (s *PolicyVersionService) GetPolicyVersion(id string) (*models.PolicyVersion, error) {
	var policy models.PolicyVersion
	if err := s.db.Where("id = ?", id).First(&policy).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			return nil, fmt.Errorf("policy version not found")
		}
		return nil, fmt.Errorf("failed to get policy: %w", err)
	}
	return &policy, nil
}

// ListPolicyVersions lists policy versions with optional filters
func (s *PolicyVersionService) ListPolicyVersions(name string, activeOnly bool) ([]models.PolicyVersion, error) {
	var policies []models.PolicyVersion
	query := s.db.Order("created_at DESC")

	if name != "" {
		query = query.Where("name = ?", name)
	}

	if activeOnly {
		query = query.Where("is_active = ?", true)
	}

	if err := query.Find(&policies).Error; err != nil {
		return nil, fmt.Errorf("failed to list policies: %w", err)
	}

	return policies, nil
}

// GetActivePolicy retrieves the currently active policy for a given name
func (s *PolicyVersionService) GetActivePolicy(name string) (*models.PolicyVersion, error) {
	var policy models.PolicyVersion
	err := s.db.Where("name = ? AND is_active = ?", name, true).First(&policy).Error
	
	if err == gorm.ErrRecordNotFound {
		return nil, fmt.Errorf("no active policy found for %s", name)
	}
	
	if err != nil {
		return nil, fmt.Errorf("failed to get active policy: %w", err)
	}

	return &policy, nil
}

// ActivatePolicy activates a policy version and deactivates the previous one
func (s *PolicyVersionService) ActivatePolicy(id string) (*models.PolicyVersion, error) {
	s.logger.Info("Activating policy", zap.String("id", id))

	// Start transaction
	tx := s.db.Begin()
	defer func() {
		if r := recover(); r != nil {
			tx.Rollback()
		}
	}()

	// Get the policy to activate
	var policy models.PolicyVersion
	if err := tx.Where("id = ?", id).First(&policy).Error; err != nil {
		tx.Rollback()
		if err == gorm.ErrRecordNotFound {
			return nil, fmt.Errorf("policy version not found")
		}
		return nil, fmt.Errorf("failed to get policy: %w", err)
	}

	// Deactivate all other versions of this policy
	if err := tx.Model(&models.PolicyVersion{}).
		Where("name = ? AND is_active = ?", policy.Name, true).
		Updates(map[string]interface{}{
			"is_active":     false,
			"deactivated_at": time.Now(),
		}).Error; err != nil {
		tx.Rollback()
		return nil, fmt.Errorf("failed to deactivate previous versions: %w", err)
	}

	// Activate the new policy
	now := time.Now()
	policy.IsActive = true
	policy.ActivatedAt = &now
	policy.DeactivatedAt = nil

	if err := tx.Save(&policy).Error; err != nil {
		tx.Rollback()
		return nil, fmt.Errorf("failed to activate policy: %w", err)
	}

	// Reload OPA engine with new policy
	if err := s.opaEngine.LoadPolicy(policy.Name, policy.RegoContent); err != nil {
		tx.Rollback()
		s.logger.Error("Failed to load policy into OPA engine", zap.Error(err))
		return nil, fmt.Errorf("failed to load policy into OPA: %w", err)
	}

	tx.Commit()

	s.logger.Info("Policy activated successfully",
		zap.String("id", policy.ID),
		zap.String("name", policy.Name),
		zap.String("version", policy.Version),
	)

	return &policy, nil
}

// DeactivatePolicy deactivates a policy version
func (s *PolicyVersionService) DeactivatePolicy(id string) (*models.PolicyVersion, error) {
	s.logger.Info("Deactivating policy", zap.String("id", id))

	var policy models.PolicyVersion
	if err := s.db.Where("id = ?", id).First(&policy).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			return nil, fmt.Errorf("policy version not found")
		}
		return nil, fmt.Errorf("failed to get policy: %w", err)
	}

	now := time.Now()
	policy.IsActive = false
	policy.DeactivatedAt = &now

	if err := s.db.Save(&policy).Error; err != nil {
		return nil, fmt.Errorf("failed to deactivate policy: %w", err)
	}

	s.logger.Info("Policy deactivated successfully",
		zap.String("id", policy.ID),
		zap.String("name", policy.Name),
	)

	return &policy, nil
}

// EnableShadowMode enables shadow mode for a policy version
func (s *PolicyVersionService) EnableShadowMode(id string, enable bool) (*models.PolicyVersion, error) {
	s.logger.Info("Toggling shadow mode",
		zap.String("id", id),
		zap.Bool("enable", enable),
	)

	var policy models.PolicyVersion
	if err := s.db.Where("id = ?", id).First(&policy).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			return nil, fmt.Errorf("policy version not found")
		}
		return nil, fmt.Errorf("failed to get policy: %w", err)
	}

	policy.IsShadow = enable
	if enable {
		// Reset metrics when enabling shadow mode
		policy.EvaluationCount = 0
		policy.DecisionDivergence = 0.0
	}

	if err := s.db.Save(&policy).Error; err != nil {
		return nil, fmt.Errorf("failed to update shadow mode: %w", err)
	}

	s.logger.Info("Shadow mode updated",
		zap.String("id", policy.ID),
		zap.Bool("enabled", enable),
	)

	return &policy, nil
}

// LoadPoliciesFromFiles loads policy files from the policy directory
func (s *PolicyVersionService) LoadPoliciesFromFiles() ([]string, error) {
	s.logger.Info("Loading policies from directory", zap.String("dir", s.policyDir))

	if s.policyDir == "" {
		return nil, fmt.Errorf("policy directory not configured")
	}

	// Check if OPA engine is available
	if s.opaEngine == nil {
		s.logger.Error("OPA engine not available")
		return nil, fmt.Errorf("OPA engine not configured")
	}

	var loadedPolicies []string

	err := filepath.Walk(s.policyDir, func(path string, info os.FileInfo, err error) error {
		if err != nil {
			return err
		}

		// Only process .rego files
		if info.IsDir() || filepath.Ext(path) != ".rego" {
			return nil
		}

		s.logger.Debug("Found policy file", zap.String("path", path))

		// Read file content
		content, err := os.ReadFile(path)
		if err != nil {
			s.logger.Error("Failed to read policy file", zap.String("path", path), zap.Error(err))
			return nil // Continue with other files
		}

		// Extract policy name from filename (without .rego extension)
		policyName := filepath.Base(path)
		policyName = policyName[:len(policyName)-5] // Remove .rego

		// Load into OPA engine
		if err := s.opaEngine.LoadPolicy(policyName, string(content)); err != nil {
			s.logger.Error("Failed to load policy into OPA",
				zap.String("name", policyName),
				zap.Error(err),
			)
			return nil // Continue with other files
		}

		loadedPolicies = append(loadedPolicies, policyName)
		s.logger.Info("Loaded policy", zap.String("name", policyName))

		return nil
	})

	if err != nil {
		return nil, fmt.Errorf("failed to walk policy directory: %w", err)
	}

	s.logger.Info("Policy loading complete",
		zap.Int("count", len(loadedPolicies)),
		zap.Strings("policies", loadedPolicies),
	)

	return loadedPolicies, nil
}

// UpdateDivergenceMetrics updates divergence metrics for a shadow policy
func (s *PolicyVersionService) UpdateDivergenceMetrics(id string, diverged bool) error {
	var policy models.PolicyVersion
	if err := s.db.Where("id = ?", id).First(&policy).Error; err != nil {
		return fmt.Errorf("failed to get policy: %w", err)
	}

	if !policy.IsShadow {
		return fmt.Errorf("policy is not in shadow mode")
	}

	// Increment evaluation count
	policy.EvaluationCount++

	// Update divergence percentage using incremental average
	if diverged {
		// Recalculate divergence: (old_divergence * old_count + 1) / new_count
		oldTotal := policy.DecisionDivergence * float64(policy.EvaluationCount-1)
		policy.DecisionDivergence = (oldTotal + 1.0) / float64(policy.EvaluationCount)
	} else {
		// Recalculate without adding divergence
		oldTotal := policy.DecisionDivergence * float64(policy.EvaluationCount-1)
		policy.DecisionDivergence = oldTotal / float64(policy.EvaluationCount)
	}

	if err := s.db.Save(&policy).Error; err != nil {
		return fmt.Errorf("failed to update metrics: %w", err)
	}

	return nil
}

// GetDivergenceStats returns divergence statistics for a shadow policy
func (s *PolicyVersionService) GetDivergenceStats(id string) (map[string]interface{}, error) {
	var policy models.PolicyVersion
	if err := s.db.Where("id = ?", id).First(&policy).Error; err != nil {
		if err == gorm.ErrRecordNotFound {
			return nil, fmt.Errorf("policy version not found")
		}
		return nil, fmt.Errorf("failed to get policy: %w", err)
	}

	if !policy.IsShadow {
		return nil, fmt.Errorf("policy is not in shadow mode")
	}

	stats := map[string]interface{}{
		"policy_id":           policy.ID,
		"name":                policy.Name,
		"version":             policy.Version,
		"evaluation_count":    policy.EvaluationCount,
		"decision_divergence": policy.DecisionDivergence,
		"divergence_percent":  fmt.Sprintf("%.2f%%", policy.DecisionDivergence*100),
	}

	return stats, nil
}
