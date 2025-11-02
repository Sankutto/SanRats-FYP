package gateway

import (
	"fmt"
	"sync"
	"time"
)

// CircuitState represents the state of a circuit breaker
type CircuitState int

const (
	// StateClosed - Circuit is closed, requests flow normally
	StateClosed CircuitState = iota
	// StateOpen - Circuit is open, requests fail fast
	StateOpen
	// StateHalfOpen - Circuit is testing if backend recovered
	StateHalfOpen
)

func (s CircuitState) String() string {
	switch s {
	case StateClosed:
		return "CLOSED"
	case StateOpen:
		return "OPEN"
	case StateHalfOpen:
		return "HALF_OPEN"
	default:
		return "UNKNOWN"
	}
}

// CircuitBreaker implements the circuit breaker pattern
type CircuitBreaker struct {
	mu sync.RWMutex

	// Configuration
	maxFailures     int           // Max failures before opening circuit
	timeout         time.Duration // Time to wait before attempting recovery
	resetTimeout    time.Duration // Time window for counting failures
	halfOpenMaxReqs int           // Max requests to test in half-open state

	// State
	state            CircuitState
	failures         int
	consecutiveSucc  int
	lastFailureTime  time.Time
	lastStateChange  time.Time
	halfOpenRequests int

	// Metrics
	totalRequests    int64
	totalSuccesses   int64
	totalFailures    int64
	totalRejections  int64
	lastAttemptTime  time.Time
}

// CircuitBreakerConfig holds configuration for circuit breaker
type CircuitBreakerConfig struct {
	MaxFailures     int           // Default: 5
	Timeout         time.Duration // Default: 60s
	ResetTimeout    time.Duration // Default: 10s
	HalfOpenMaxReqs int           // Default: 3
}

// NewCircuitBreaker creates a new circuit breaker
func NewCircuitBreaker(config CircuitBreakerConfig) *CircuitBreaker {
	// Set defaults
	if config.MaxFailures == 0 {
		config.MaxFailures = 5
	}
	if config.Timeout == 0 {
		config.Timeout = 60 * time.Second
	}
	if config.ResetTimeout == 0 {
		config.ResetTimeout = 10 * time.Second
	}
	if config.HalfOpenMaxReqs == 0 {
		config.HalfOpenMaxReqs = 3
	}

	return &CircuitBreaker{
		maxFailures:     config.MaxFailures,
		timeout:         config.Timeout,
		resetTimeout:    config.ResetTimeout,
		halfOpenMaxReqs: config.HalfOpenMaxReqs,
		state:           StateClosed,
		lastStateChange: time.Now(),
	}
}

// Call executes a function through the circuit breaker
func (cb *CircuitBreaker) Call(fn func() error) error {
	// Check if we can proceed
	if !cb.canProceed() {
		cb.recordRejection()
		return fmt.Errorf("circuit breaker is OPEN")
	}

	// Execute function
	err := fn()

	// Record result
	if err != nil {
		cb.recordFailure()
		return err
	}

	cb.recordSuccess()
	return nil
}

// canProceed checks if request can proceed based on circuit state
func (cb *CircuitBreaker) canProceed() bool {
	cb.mu.Lock()
	defer cb.mu.Unlock()

	now := time.Now()
	cb.totalRequests++
	cb.lastAttemptTime = now

	switch cb.state {
	case StateClosed:
		// Reset failure count if reset timeout has passed
		if !cb.lastFailureTime.IsZero() && now.Sub(cb.lastFailureTime) > cb.resetTimeout {
			cb.failures = 0
		}
		return true

	case StateOpen:
		// Check if timeout has elapsed to move to half-open
		if now.Sub(cb.lastStateChange) >= cb.timeout {
			cb.setState(StateHalfOpen)
			cb.halfOpenRequests = 0
			return true
		}
		return false

	case StateHalfOpen:
		// Allow limited requests in half-open state
		if cb.halfOpenRequests < cb.halfOpenMaxReqs {
			cb.halfOpenRequests++
			return true
		}
		return false

	default:
		return false
	}
}

// recordSuccess records a successful request
func (cb *CircuitBreaker) recordSuccess() {
	cb.mu.Lock()
	defer cb.mu.Unlock()

	cb.totalSuccesses++
	cb.consecutiveSucc++

	switch cb.state {
	case StateClosed:
		// Reset failures on success
		cb.failures = 0

	case StateHalfOpen:
		// If we've had enough successful requests, close the circuit
		if cb.consecutiveSucc >= cb.halfOpenMaxReqs {
			cb.setState(StateClosed)
			cb.failures = 0
			cb.consecutiveSucc = 0
			cb.halfOpenRequests = 0
		}
	}
}

// recordFailure records a failed request
func (cb *CircuitBreaker) recordFailure() {
	cb.mu.Lock()
	defer cb.mu.Unlock()

	cb.totalFailures++
	cb.failures++
	cb.consecutiveSucc = 0
	cb.lastFailureTime = time.Now()

	switch cb.state {
	case StateClosed:
		// Open circuit if max failures reached
		if cb.failures >= cb.maxFailures {
			cb.setState(StateOpen)
		}

	case StateHalfOpen:
		// Immediately open circuit on any failure in half-open state
		cb.setState(StateOpen)
		cb.halfOpenRequests = 0
	}
}

// recordRejection records a rejected request
func (cb *CircuitBreaker) recordRejection() {
	cb.mu.Lock()
	defer cb.mu.Unlock()
	cb.totalRejections++
}

// setState changes the circuit breaker state
func (cb *CircuitBreaker) setState(newState CircuitState) {
	if cb.state != newState {
		cb.state = newState
		cb.lastStateChange = time.Now()
	}
}

// GetState returns the current circuit breaker state
func (cb *CircuitBreaker) GetState() CircuitState {
	cb.mu.RLock()
	defer cb.mu.RUnlock()
	return cb.state
}

// GetMetrics returns circuit breaker metrics
func (cb *CircuitBreaker) GetMetrics() CircuitBreakerMetrics {
	cb.mu.RLock()
	defer cb.mu.RUnlock()

	return CircuitBreakerMetrics{
		State:              cb.state,
		Failures:           cb.failures,
		ConsecutiveSuccess: cb.consecutiveSucc,
		TotalRequests:      cb.totalRequests,
		TotalSuccesses:     cb.totalSuccesses,
		TotalFailures:      cb.totalFailures,
		TotalRejections:    cb.totalRejections,
		LastStateChange:    cb.lastStateChange,
		LastAttemptTime:    cb.lastAttemptTime,
	}
}

// Reset resets the circuit breaker to closed state
func (cb *CircuitBreaker) Reset() {
	cb.mu.Lock()
	defer cb.mu.Unlock()

	cb.state = StateClosed
	cb.failures = 0
	cb.consecutiveSucc = 0
	cb.halfOpenRequests = 0
	cb.lastStateChange = time.Now()
}

// CircuitBreakerMetrics holds metrics for a circuit breaker
type CircuitBreakerMetrics struct {
	State              CircuitState
	Failures           int
	ConsecutiveSuccess int
	TotalRequests      int64
	TotalSuccesses     int64
	TotalFailures      int64
	TotalRejections    int64
	LastStateChange    time.Time
	LastAttemptTime    time.Time
}

// CircuitBreakerManager manages circuit breakers per backend
type CircuitBreakerManager struct {
	mu       sync.RWMutex
	breakers map[string]*CircuitBreaker
	config   CircuitBreakerConfig
}

// NewCircuitBreakerManager creates a new circuit breaker manager
func NewCircuitBreakerManager(config CircuitBreakerConfig) *CircuitBreakerManager {
	return &CircuitBreakerManager{
		breakers: make(map[string]*CircuitBreaker),
		config:   config,
	}
}

// GetBreaker gets or creates a circuit breaker for a backend
func (m *CircuitBreakerManager) GetBreaker(backendID string) *CircuitBreaker {
	m.mu.RLock()
	breaker, exists := m.breakers[backendID]
	m.mu.RUnlock()

	if exists {
		return breaker
	}

	// Create new breaker
	m.mu.Lock()
	defer m.mu.Unlock()

	// Double-check after acquiring write lock
	if breaker, exists := m.breakers[backendID]; exists {
		return breaker
	}

	breaker = NewCircuitBreaker(m.config)
	m.breakers[backendID] = breaker
	return breaker
}

// GetAllMetrics returns metrics for all circuit breakers
func (m *CircuitBreakerManager) GetAllMetrics() map[string]CircuitBreakerMetrics {
	m.mu.RLock()
	defer m.mu.RUnlock()

	metrics := make(map[string]CircuitBreakerMetrics)
	for backendID, breaker := range m.breakers {
		metrics[backendID] = breaker.GetMetrics()
	}
	return metrics
}

// ResetAll resets all circuit breakers
func (m *CircuitBreakerManager) ResetAll() {
	m.mu.RLock()
	defer m.mu.RUnlock()

	for _, breaker := range m.breakers {
		breaker.Reset()
	}
}

// RemoveBreaker removes a circuit breaker for a backend
func (m *CircuitBreakerManager) RemoveBreaker(backendID string) {
	m.mu.Lock()
	defer m.mu.Unlock()
	delete(m.breakers, backendID)
}
