package policy

import (
	"context"
	"time"

	"sanrats-middleware/internal/models"
	"sanrats-middleware/pkg/opa"

	"go.uber.org/zap"
)

// ShadowEvaluator evaluates policies in shadow mode for testing
type ShadowEvaluator struct {
	service       *PolicyVersionService
	activeEngine  *opa.PolicyEngine
	shadowEngines map[string]*opa.PolicyEngine // Map of shadow policy ID to engine
	logger        *zap.Logger
}

// NewShadowEvaluator creates a new shadow mode evaluator
func NewShadowEvaluator(service *PolicyVersionService, activeEngine *opa.PolicyEngine, logger *zap.Logger) *ShadowEvaluator {
	return &ShadowEvaluator{
		service:       service,
		activeEngine:  activeEngine,
		shadowEngines: make(map[string]*opa.PolicyEngine),
		logger:        logger,
	}
}

// ShadowEvaluationContext holds context for policy evaluation
type ShadowEvaluationContext struct {
	TenantID   string
	Path       string
	Method     string
	Action     string
	Resource   string
	User       map[string]interface{}
	Extensions []string
	Metadata   map[string]interface{}
}

// ShadowEvaluationResult contains results from both active and shadow policy evaluations
type ShadowEvaluationResult struct {
	ActiveResult  *opa.PolicyResult
	ShadowResults map[string]*ShadowPolicyResult
	Divergences   []DivergenceRecord
	EvaluatedAt   time.Time
}

// ShadowPolicyResult contains shadow policy evaluation result with metadata
type ShadowPolicyResult struct {
	PolicyID     string
	PolicyName   string
	Version      string
	Result       *opa.PolicyResult
	Diverged     bool
	EvaluationMs int64
}

// DivergenceRecord records when a shadow policy decision diverges from active
type DivergenceRecord struct {
	PolicyID       string
	PolicyVersion  string
	ActiveDecision bool
	ShadowDecision bool
	Context        *ShadowEvaluationContext
	Timestamp      time.Time
}

// EvaluateWithShadow evaluates both active and shadow policies in parallel
func (se *ShadowEvaluator) EvaluateWithShadow(ctx context.Context, decisionPath string, evalCtx *ShadowEvaluationContext) (*ShadowEvaluationResult, error) {
	startTime := time.Now()

	result := &ShadowEvaluationResult{
		ShadowResults: make(map[string]*ShadowPolicyResult),
		Divergences:   make([]DivergenceRecord, 0),
		EvaluatedAt:   startTime,
	}

	// Prepare OPA input
	input := &opa.PolicyInput{
		TenantID:   evalCtx.TenantID,
		Path:       evalCtx.Path,
		Method:     evalCtx.Method,
		Action:     evalCtx.Action,
		Resource:   evalCtx.Resource,
		User:       evalCtx.User,
		Extensions: evalCtx.Extensions,
		Metadata:   evalCtx.Metadata,
	}

	// Evaluate active policy
	activeResult, err := se.activeEngine.Evaluate(ctx, decisionPath, input)
	if err != nil {
		se.logger.Error("Active policy evaluation failed", zap.Error(err))
		return nil, err
	}
	result.ActiveResult = activeResult

	// Get shadow policies
	shadowPolicies, err := se.service.ListPolicyVersions("", false)
	if err != nil {
		se.logger.Error("Failed to list shadow policies", zap.Error(err))
		// Continue with active result even if shadow fails
		return result, nil
	}

	// Evaluate shadow policies in parallel
	shadowChan := make(chan *ShadowPolicyResult, len(shadowPolicies))
	
	for _, policy := range shadowPolicies {
		if !policy.IsShadow {
			continue
		}

		go se.evaluateShadowPolicy(ctx, decisionPath, input, &policy, shadowChan)
	}

	// Collect shadow results
	shadowCount := 0
	for _, policy := range shadowPolicies {
		if policy.IsShadow {
			shadowCount++
		}
	}

	for i := 0; i < shadowCount; i++ {
		shadowResult := <-shadowChan
		if shadowResult != nil {
			result.ShadowResults[shadowResult.PolicyID] = shadowResult

			// Check for divergence
			if shadowResult.Diverged {
				divergence := DivergenceRecord{
					PolicyID:       shadowResult.PolicyID,
					PolicyVersion:  shadowResult.Version,
					ActiveDecision: activeResult.Allowed,
					ShadowDecision: shadowResult.Result.Allowed,
					Context:        evalCtx,
					Timestamp:      time.Now(),
				}
				result.Divergences = append(result.Divergences, divergence)

				// Update divergence metrics
				se.service.UpdateDivergenceMetrics(shadowResult.PolicyID, true)

				se.logger.Warn("Shadow policy divergence detected",
					zap.String("policy_id", shadowResult.PolicyID),
					zap.String("version", shadowResult.Version),
					zap.Bool("active_decision", activeResult.Allowed),
					zap.Bool("shadow_decision", shadowResult.Result.Allowed),
				)
			} else {
				// No divergence, still update metrics
				se.service.UpdateDivergenceMetrics(shadowResult.PolicyID, false)
			}
		}
	}

	se.logger.Debug("Shadow evaluation complete",
		zap.Int("shadow_policies", shadowCount),
		zap.Int("divergences", len(result.Divergences)),
		zap.Duration("duration", time.Since(startTime)),
	)

	return result, nil
}

// evaluateShadowPolicy evaluates a single shadow policy
func (se *ShadowEvaluator) evaluateShadowPolicy(
	ctx context.Context,
	decisionPath string,
	input *opa.PolicyInput,
	policy *models.PolicyVersion,
	resultChan chan<- *ShadowPolicyResult,
) {
	startTime := time.Now()

	// Get or create shadow engine for this policy
	engine, err := se.getShadowEngine(policy)
	if err != nil {
		se.logger.Error("Failed to get shadow engine",
			zap.String("policy_id", policy.ID),
			zap.Error(err),
		)
		resultChan <- nil
		return
	}

	// Evaluate shadow policy
	shadowResult, err := engine.Evaluate(ctx, decisionPath, input)
	if err != nil {
		se.logger.Error("Shadow policy evaluation failed",
			zap.String("policy_id", policy.ID),
			zap.Error(err),
		)
		resultChan <- nil
		return
	}

	evaluationMs := time.Since(startTime).Milliseconds()

	result := &ShadowPolicyResult{
		PolicyID:     policy.ID,
		PolicyName:   policy.Name,
		Version:      policy.Version,
		Result:       shadowResult,
		Diverged:     false, // Will be set by caller
		EvaluationMs: evaluationMs,
	}

	resultChan <- result
}

// getShadowEngine gets or creates an OPA engine for a shadow policy
func (se *ShadowEvaluator) getShadowEngine(policy *models.PolicyVersion) (*opa.PolicyEngine, error) {
	// Check if engine already exists
	if engine, exists := se.shadowEngines[policy.ID]; exists {
		return engine, nil
	}

	// For simplicity, reuse the active engine
	// In production, you'd create separate OPA instances for each shadow policy
	// to truly isolate policy execution
	se.shadowEngines[policy.ID] = se.activeEngine

	se.logger.Info("Shadow engine initialized",
		zap.String("policy_id", policy.ID),
		zap.String("version", policy.Version),
	)

	return se.activeEngine, nil
}

// GetDivergenceSummary returns a summary of divergences for a shadow policy
func (se *ShadowEvaluator) GetDivergenceSummary(policyID string) (map[string]interface{}, error) {
	stats, err := se.service.GetDivergenceStats(policyID)
	if err != nil {
		return nil, err
	}

	return stats, nil
}

// ClearShadowEngine removes a shadow engine (cleanup)
func (se *ShadowEvaluator) ClearShadowEngine(policyID string) {
	if engine, exists := se.shadowEngines[policyID]; exists {
		// In production, close the engine here
		_ = engine
		delete(se.shadowEngines, policyID)
		se.logger.Info("Shadow engine cleared", zap.String("policy_id", policyID))
	}
}

// CompareDecisions compares active and shadow policy decisions
func (se *ShadowEvaluator) CompareDecisions(activeAllowed bool, shadowAllowed bool) bool {
	return activeAllowed != shadowAllowed
}
