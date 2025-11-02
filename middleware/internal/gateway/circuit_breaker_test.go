package gateway

import (
	"errors"
	"testing"
	"time"

	"github.com/stretchr/testify/assert"
)

// TestCircuitBreakerClosed tests circuit breaker in closed state
func TestCircuitBreakerClosed(t *testing.T) {
	cb := NewCircuitBreaker(CircuitBreakerConfig{
		MaxFailures:  3,
		Timeout:      time.Second * 60,
		ResetTimeout: time.Second * 10,
	})

	// Initial state should be closed
	assert.Equal(t, StateClosed, cb.GetState())

	// Successful requests should keep circuit closed
	for i := 0; i < 5; i++ {
		err := cb.Call(func() error {
			return nil
		})
		assert.NoError(t, err)
		assert.Equal(t, StateClosed, cb.GetState())
	}

	metrics := cb.GetMetrics()
	assert.Equal(t, int64(5), metrics.TotalSuccesses)
	assert.Equal(t, int64(0), metrics.TotalFailures)
}

// TestCircuitBreakerOpens tests circuit breaker opening on failures
func TestCircuitBreakerOpens(t *testing.T) {
	cb := NewCircuitBreaker(CircuitBreakerConfig{
		MaxFailures:  3,
		Timeout:      time.Second * 60,
		ResetTimeout: time.Second * 10,
	})

	assert.Equal(t, StateClosed, cb.GetState())

	// Trigger failures to open circuit
	for i := 0; i < 3; i++ {
		err := cb.Call(func() error {
			return errors.New("backend error")
		})
		assert.Error(t, err)
	}

	// Circuit should be open now
	assert.Equal(t, StateOpen, cb.GetState())

	// Requests should be rejected while open
	err := cb.Call(func() error {
		return nil
	})
	assert.Error(t, err)
	assert.Contains(t, err.Error(), "circuit breaker is OPEN")

	metrics := cb.GetMetrics()
	assert.Equal(t, int64(0), metrics.TotalSuccesses)
	assert.Equal(t, int64(3), metrics.TotalFailures)
	assert.Equal(t, int64(1), metrics.TotalRejections)
}

// TestCircuitBreakerHalfOpen tests circuit breaker half-open state
func TestCircuitBreakerHalfOpen(t *testing.T) {
	cb := NewCircuitBreaker(CircuitBreakerConfig{
		MaxFailures:     3,
		Timeout:         time.Millisecond * 100, // Short timeout for testing
		ResetTimeout:    time.Second * 10,
		HalfOpenMaxReqs: 2,
	})

	// Open the circuit
	for i := 0; i < 3; i++ {
		cb.Call(func() error {
			return errors.New("error")
		})
	}
	assert.Equal(t, StateOpen, cb.GetState())

	// Wait for timeout
	time.Sleep(time.Millisecond * 150)

	// Next request should move to half-open
	err := cb.Call(func() error {
		return nil
	})
	assert.NoError(t, err)
	assert.Equal(t, StateHalfOpen, cb.GetState())

	// Subsequent successful requests should close circuit
	err = cb.Call(func() error {
		return nil
	})
	assert.NoError(t, err)

	// Should be closed after enough successful requests
	assert.Equal(t, StateClosed, cb.GetState())
}

// TestCircuitBreakerHalfOpenFails tests failure in half-open state
func TestCircuitBreakerHalfOpenFails(t *testing.T) {
	cb := NewCircuitBreaker(CircuitBreakerConfig{
		MaxFailures:     3,
		Timeout:         time.Millisecond * 100,
		ResetTimeout:    time.Second * 10,
		HalfOpenMaxReqs: 2,
	})

	// Open the circuit
	for i := 0; i < 3; i++ {
		cb.Call(func() error {
			return errors.New("error")
		})
	}
	assert.Equal(t, StateOpen, cb.GetState())

	// Wait for timeout
	time.Sleep(time.Millisecond * 150)

	// Move to half-open
	cb.Call(func() error {
		return nil
	})
	assert.Equal(t, StateHalfOpen, cb.GetState())

	// Failure in half-open should immediately reopen circuit
	err := cb.Call(func() error {
		return errors.New("still failing")
	})
	assert.Error(t, err)
	assert.Equal(t, StateOpen, cb.GetState())
}

// TestCircuitBreakerReset tests manual reset
func TestCircuitBreakerReset(t *testing.T) {
	cb := NewCircuitBreaker(CircuitBreakerConfig{
		MaxFailures: 3,
	})

	// Open the circuit
	for i := 0; i < 3; i++ {
		cb.Call(func() error {
			return errors.New("error")
		})
	}
	assert.Equal(t, StateOpen, cb.GetState())

	// Manual reset
	cb.Reset()
	assert.Equal(t, StateClosed, cb.GetState())

	// Should work normally after reset
	err := cb.Call(func() error {
		return nil
	})
	assert.NoError(t, err)
}

// TestCircuitBreakerResetTimeout tests automatic reset of failure count
func TestCircuitBreakerResetTimeout(t *testing.T) {
	cb := NewCircuitBreaker(CircuitBreakerConfig{
		MaxFailures:  3,
		ResetTimeout: time.Millisecond * 100,
	})

	// Add 2 failures
	cb.Call(func() error {
		return errors.New("error")
	})
	cb.Call(func() error {
		return errors.New("error")
	})

	metrics := cb.GetMetrics()
	assert.Equal(t, 2, metrics.Failures)

	// Wait for reset timeout
	time.Sleep(time.Millisecond * 150)

	// Successful call should reset failure count
	cb.Call(func() error {
		return nil
	})

	metrics = cb.GetMetrics()
	assert.Equal(t, 0, metrics.Failures)
	assert.Equal(t, StateClosed, cb.GetState())
}

// TestCircuitBreakerMetrics tests metrics collection
func TestCircuitBreakerMetrics(t *testing.T) {
	cb := NewCircuitBreaker(CircuitBreakerConfig{
		MaxFailures: 5,
	})

	// Mix of successes and failures
	cb.Call(func() error { return nil })
	cb.Call(func() error { return nil })
	cb.Call(func() error { return errors.New("error") })
	cb.Call(func() error { return errors.New("error") })
	cb.Call(func() error { return errors.New("error") })

	metrics := cb.GetMetrics()
	assert.Equal(t, int64(5), metrics.TotalRequests)
	assert.Equal(t, int64(2), metrics.TotalSuccesses)
	assert.Equal(t, int64(3), metrics.TotalFailures)
	assert.Equal(t, 3, metrics.Failures) // Current consecutive failure count
	assert.Equal(t, StateClosed, metrics.State)

	// Success should reset failure counter in closed state
	cb.Call(func() error { return nil })
	metrics = cb.GetMetrics()
	assert.Equal(t, int64(6), metrics.TotalRequests)
	assert.Equal(t, int64(3), metrics.TotalSuccesses)
	assert.Equal(t, 0, metrics.Failures) // Failures reset after success
}

// TestCircuitBreakerConcurrency tests concurrent access
func TestCircuitBreakerConcurrency(t *testing.T) {
	cb := NewCircuitBreaker(CircuitBreakerConfig{
		MaxFailures: 100,
	})

	done := make(chan bool)
	numGoroutines := 50

	// Launch concurrent requests
	for i := 0; i < numGoroutines; i++ {
		go func(id int) {
			for j := 0; j < 10; j++ {
				if id%2 == 0 {
					cb.Call(func() error { return nil })
				} else {
					cb.Call(func() error { return errors.New("error") })
				}
			}
			done <- true
		}(i)
	}

	// Wait for all goroutines
	for i := 0; i < numGoroutines; i++ {
		<-done
	}

	metrics := cb.GetMetrics()
	assert.Equal(t, int64(500), metrics.TotalRequests)
	assert.Equal(t, int64(250), metrics.TotalSuccesses)
	assert.Equal(t, int64(250), metrics.TotalFailures)
}

// TestCircuitBreakerManager tests circuit breaker manager
func TestCircuitBreakerManager(t *testing.T) {
	config := CircuitBreakerConfig{
		MaxFailures: 3,
	}
	manager := NewCircuitBreakerManager(config)

	// Get breaker for backend1
	cb1 := manager.GetBreaker("backend-1")
	assert.NotNil(t, cb1)

	// Get same breaker again - should return the same instance
	cb1Again := manager.GetBreaker("backend-1")
	assert.Equal(t, cb1, cb1Again)

	// Get different breaker for backend2 - should be different instance
	cb2 := manager.GetBreaker("backend-2")
	assert.NotNil(t, cb2)
	// Can't compare pointers directly, check they operate independently
	
	// Test operations on different breakers
	cb1.Call(func() error { return nil })
	cb2.Call(func() error { return errors.New("error") })

	// Get metrics for all
	allMetrics := manager.GetAllMetrics()
	assert.Equal(t, 2, len(allMetrics))
	assert.Equal(t, int64(1), allMetrics["backend-1"].TotalSuccesses)
	assert.Equal(t, int64(1), allMetrics["backend-2"].TotalFailures)
}

// TestCircuitBreakerManagerResetAll tests resetting all breakers
func TestCircuitBreakerManagerResetAll(t *testing.T) {
	manager := NewCircuitBreakerManager(CircuitBreakerConfig{
		MaxFailures: 2,
	})

	// Open circuits for multiple backends
	cb1 := manager.GetBreaker("backend-1")
	cb2 := manager.GetBreaker("backend-2")

	for i := 0; i < 3; i++ {
		cb1.Call(func() error { return errors.New("error") })
		cb2.Call(func() error { return errors.New("error") })
	}

	assert.Equal(t, StateOpen, cb1.GetState())
	assert.Equal(t, StateOpen, cb2.GetState())

	// Reset all
	manager.ResetAll()

	assert.Equal(t, StateClosed, cb1.GetState())
	assert.Equal(t, StateClosed, cb2.GetState())
}

// TestCircuitBreakerManagerRemove tests removing a breaker
func TestCircuitBreakerManagerRemove(t *testing.T) {
	manager := NewCircuitBreakerManager(CircuitBreakerConfig{})

	// Add breakers
	cb1 := manager.GetBreaker("backend-1")
	manager.GetBreaker("backend-2")

	// Record some activity
	cb1.Call(func() error { return nil })

	allMetrics := manager.GetAllMetrics()
	assert.Equal(t, 2, len(allMetrics))

	// Remove backend-1
	manager.RemoveBreaker("backend-1")

	allMetrics = manager.GetAllMetrics()
	assert.Equal(t, 1, len(allMetrics))
	assert.NotContains(t, allMetrics, "backend-1")
}

// TestCircuitBreakerStateTransitions tests all state transitions
func TestCircuitBreakerStateTransitions(t *testing.T) {
	cb := NewCircuitBreaker(CircuitBreakerConfig{
		MaxFailures:     2,
		Timeout:         time.Millisecond * 100,
		HalfOpenMaxReqs: 2,
	})

	// State 1: CLOSED
	assert.Equal(t, StateClosed, cb.GetState())

	// State 2: CLOSED → OPEN (after max failures)
	cb.Call(func() error { return errors.New("error") })
	cb.Call(func() error { return errors.New("error") })
	assert.Equal(t, StateOpen, cb.GetState())

	// State 3: OPEN → HALF_OPEN (after timeout)
	time.Sleep(time.Millisecond * 150)
	cb.Call(func() error { return nil })
	assert.Equal(t, StateHalfOpen, cb.GetState())

	// State 4: HALF_OPEN → CLOSED (after successful requests)
	cb.Call(func() error { return nil })
	assert.Equal(t, StateClosed, cb.GetState())

	// State 5: CLOSED → OPEN again
	cb.Call(func() error { return errors.New("error") })
	cb.Call(func() error { return errors.New("error") })
	assert.Equal(t, StateOpen, cb.GetState())

	// State 6: OPEN → HALF_OPEN → OPEN (failure in half-open)
	time.Sleep(time.Millisecond * 150)
	cb.Call(func() error { return nil })
	assert.Equal(t, StateHalfOpen, cb.GetState())
	cb.Call(func() error { return errors.New("error") })
	assert.Equal(t, StateOpen, cb.GetState())
}

// BenchmarkCircuitBreakerClosed benchmarks closed state performance
func BenchmarkCircuitBreakerClosed(b *testing.B) {
	cb := NewCircuitBreaker(CircuitBreakerConfig{})

	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		cb.Call(func() error {
			return nil
		})
	}
}

// BenchmarkCircuitBreakerOpen benchmarks open state performance
func BenchmarkCircuitBreakerOpen(b *testing.B) {
	cb := NewCircuitBreaker(CircuitBreakerConfig{
		MaxFailures: 1,
	})

	// Open the circuit
	cb.Call(func() error {
		return errors.New("error")
	})

	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		cb.Call(func() error {
			return nil
		})
	}
}

// BenchmarkCircuitBreakerManager benchmarks manager operations
func BenchmarkCircuitBreakerManager(b *testing.B) {
	manager := NewCircuitBreakerManager(CircuitBreakerConfig{})

	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		backendID := "backend-1"
		cb := manager.GetBreaker(backendID)
		cb.Call(func() error {
			return nil
		})
	}
}
