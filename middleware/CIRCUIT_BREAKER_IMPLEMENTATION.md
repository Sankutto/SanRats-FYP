# Circuit Breaker Implementation

## Overview

The circuit breaker pattern prevents cascading failures by detecting when a backend service is failing and temporarily stopping requests to it, allowing the service time to recover.

## Implementation Details

### File: `internal/gateway/circuit_breaker.go` (339 lines)

## Circuit States

The circuit breaker has three states:

```
┌─────────────┐                ┌──────────────┐                ┌────────────────┐
│   CLOSED    │───failures─────>│     OPEN     │───timeout──────>│   HALF-OPEN    │
│  (Normal)   │                 │ (Failing)    │                 │  (Testing)     │
└─────────────┘                 └──────────────┘                 └────────────────┘
      ^                                                                    │
      │                                                                    │
      └──────────────────────────successful requests──────────────────────┘
                                 (or immediate failure → OPEN)
```

### 1. **CLOSED** (Normal Operation)
- All requests pass through
- Failures are counted
- Success resets failure counter
- After `maxFailures` consecutive failures → **OPEN**

### 2. **OPEN** (Circuit Tripped)
- All requests are immediately rejected with error
- No actual calls to backend
- State persists for `timeout` duration (60 seconds)
- After timeout → **HALF-OPEN**

### 3. **HALF-OPEN** (Testing Recovery)
- Limited requests allowed (controlled by `halfOpenMaxReqs`)
- If successful requests reach threshold → **CLOSED**
- Any failure immediately → **OPEN**

## Configuration

```go
type CircuitBreakerConfig struct {
    MaxFailures     int           // Failures before opening (default: 5)
    Timeout         time.Duration // How long to stay open (default: 60s)
    ResetTimeout    time.Duration // Reset failure count after success (default: 10s)
    HalfOpenMaxReqs int           // Successful requests to close (default: 3)
}
```

## Key Components

### CircuitBreaker Struct

```go
type CircuitBreaker struct {
    mu                sync.RWMutex
    maxFailures       int
    timeout           time.Duration
    resetTimeout      time.Duration
    halfOpenMaxReqs   int
    state             CircuitState
    failures          int
    consecutiveSucc   int
    lastFailureTime   time.Time
    lastStateChange   time.Time
    halfOpenRequests  int
    
    // Metrics
    totalRequests     int64
    totalSuccesses    int64
    totalFailures     int64
    totalRejections   int64
    lastAttemptTime   time.Time
}
```

### Main Methods

#### `Call(fn func() error) error`
Executes a function through the circuit breaker:

```go
cb := NewCircuitBreaker(CircuitBreakerConfig{})

err := cb.Call(func() error {
    // Your backend call here
    return makeBackendRequest()
})

if err != nil {
    if strings.Contains(err.Error(), "circuit breaker is OPEN") {
        // Circuit is open, don't retry
    } else {
        // Actual backend error
    }
}
```

#### `GetState() CircuitState`
Returns current state (Closed, Open, or HalfOpen)

#### `GetMetrics() CircuitBreakerMetrics`
Returns comprehensive metrics:
- Total requests, successes, failures, rejections
- Current state and failure count
- State change timestamps

#### `Reset()`
Manually reset circuit to closed state

## CircuitBreakerManager

Manages multiple circuit breakers (one per backend):

```go
manager := NewCircuitBreakerManager(CircuitBreakerConfig{
    MaxFailures: 5,
    Timeout:     60 * time.Second,
})

// Get or create breaker for specific backend
cb := manager.GetBreaker("backend-1")

// Get metrics for all backends
allMetrics := manager.GetAllMetrics()

// Reset all circuits
manager.ResetAll()

// Remove specific breaker
manager.RemoveBreaker("backend-1")
```

## Usage Example

### Basic Usage

```go
config := CircuitBreakerConfig{
    MaxFailures:     5,
    Timeout:         60 * time.Second,
    ResetTimeout:    10 * time.Second,
    HalfOpenMaxReqs: 3,
}

cb := NewCircuitBreaker(config)

// Execute request through circuit breaker
err := cb.Call(func() error {
    resp, err := http.Get("http://backend/api/endpoint")
    if err != nil {
        return err
    }
    defer resp.Body.Close()
    
    if resp.StatusCode >= 500 {
        return fmt.Errorf("server error: %d", resp.StatusCode)
    }
    
    return nil
})

if err != nil {
    log.Printf("Request failed: %v", err)
}
```

### With Proxy Integration (Coming Soon)

```go
// In ProxyHandler
backendURL := "http://backend:8080"
cb := circuitBreakerManager.GetBreaker(backendURL)

err := cb.Call(func() error {
    return forwardRequest(c, backendURL, route)
})

if err != nil {
    if cb.GetState() == StateOpen {
        c.JSON(503, gin.H{"error": "Service temporarily unavailable"})
    } else {
        c.JSON(502, gin.H{"error": "Bad gateway"})
    }
    return
}
```

## Test Results

All 12 tests passing:

```
✅ TestCircuitBreakerClosed          - Normal operation with successes
✅ TestCircuitBreakerOpens           - Opens after max failures
✅ TestCircuitBreakerHalfOpen        - Transitions to half-open and back to closed
✅ TestCircuitBreakerHalfOpenFails   - Returns to open on half-open failure
✅ TestCircuitBreakerReset           - Manual reset functionality
✅ TestCircuitBreakerResetTimeout    - Automatic failure counter reset
✅ TestCircuitBreakerMetrics         - Accurate metrics collection
✅ TestCircuitBreakerConcurrency     - Thread-safe concurrent access
✅ TestCircuitBreakerManager         - Per-backend breaker management
✅ TestCircuitBreakerManagerResetAll - Reset all breakers
✅ TestCircuitBreakerManagerRemove   - Remove specific breaker
✅ TestCircuitBreakerStateTransitions - Complete state machine verification
```

## Performance Benchmarks

```
BenchmarkCircuitBreakerClosed-12    22,195,218 ops    48.32 ns/op    0 B/op    0 allocs/op
BenchmarkCircuitBreakerOpen-12      11,449,353 ops    92.60 ns/op   40 B/op    2 allocs/op
BenchmarkCircuitBreakerManager-12   17,290,941 ops    60.67 ns/op    0 B/op    0 allocs/op
```

**Key Performance Insights:**
- **Closed state**: Extremely fast (~48 ns) with zero allocations
- **Open state**: Fast rejection (~93 ns) with minimal allocations for error message
- **Manager**: Efficient lookup (~61 ns) with zero allocations
- Can handle **20+ million operations/second** in normal operation
- Thread-safe with minimal lock contention

## Metrics Example

```go
metrics := cb.GetMetrics()

fmt.Printf("State: %s\n", metrics.State)
fmt.Printf("Total Requests: %d\n", metrics.TotalRequests)
fmt.Printf("Success Rate: %.2f%%\n", 
    float64(metrics.TotalSuccesses)/float64(metrics.TotalRequests)*100)
fmt.Printf("Current Failures: %d/%d\n", metrics.Failures, metrics.MaxFailures)
fmt.Printf("Rejected Requests: %d\n", metrics.TotalRejections)
```

## State Transition Examples

### Example 1: Normal Operation → Circuit Opens

```
Request 1: Success  → State: CLOSED, Failures: 0
Request 2: Success  → State: CLOSED, Failures: 0
Request 3: Failure  → State: CLOSED, Failures: 1
Request 4: Failure  → State: CLOSED, Failures: 2
Request 5: Failure  → State: CLOSED, Failures: 3
Request 6: Failure  → State: CLOSED, Failures: 4
Request 7: Failure  → State: OPEN,   Failures: 5  ← Circuit opens!
Request 8: Rejected → State: OPEN,   Rejections: 1
```

### Example 2: Circuit Recovers

```
Time 0s:  State: OPEN (waiting for timeout)
Time 60s: State: OPEN → HALF-OPEN (timeout elapsed)
Request 1: Success → State: HALF-OPEN, Successes: 1/3
Request 2: Success → State: HALF-OPEN, Successes: 2/3
Request 3: Success → State: CLOSED,    Successes: 3/3 ← Circuit closes!
```

### Example 3: Half-Open Fails

```
Time 0s:  State: OPEN
Time 60s: State: HALF-OPEN
Request 1: Success → State: HALF-OPEN, Successes: 1/3
Request 2: Failure → State: OPEN ← Immediately back to open!
```

## Integration Checklist

To integrate circuit breaker with the proxy:

- [ ] Add circuit breaker check in `ProxyHandler` before forwarding
- [ ] Wrap `forwardRequest()` calls with circuit breaker
- [ ] Update backend selection to skip backends with open circuits
- [ ] Add circuit breaker metrics to Prometheus
- [ ] Add circuit breaker status to health check endpoint
- [ ] Update route configuration to enable/disable per route
- [ ] Add manual circuit reset endpoint for ops team
- [ ] Document circuit breaker behavior in API docs

## Best Practices

1. **Failure Detection**: Only count genuine failures (5xx errors, timeouts, connection errors)
2. **Don't Count**: Client errors (4xx), validation errors, authorization failures
3. **Timeout Values**: 
   - `timeout`: 30-60 seconds for most services
   - `resetTimeout`: 5-10 seconds
   - Adjust based on service recovery time
4. **Max Failures**: Start with 5-10, adjust based on traffic volume
5. **Monitoring**: Always monitor circuit state changes and rejection rates
6. **Alerting**: Alert ops team when circuits open frequently

## Future Enhancements

- [ ] Exponential backoff for half-open attempts
- [ ] Adaptive thresholds based on traffic patterns
- [ ] Circuit state persistence (survive restarts)
- [ ] Per-endpoint circuit breakers (not just per-backend)
- [ ] Integration with distributed tracing
- [ ] Advanced metrics (mean time to recovery, etc.)
- [ ] Circuit state synchronization across instances (Redis)

## Related Documentation

- [PROXY_IMPLEMENTATION.md](./PROXY_IMPLEMENTATION.md) - Reverse proxy implementation
- [TESTING_STATUS.md](./TESTING_STATUS.md) - Overall testing status
- [README.md](./README.md) - Project overview

---

**Status**: ✅ Implementation Complete | ✅ Tests Passing (12/12) | ✅ Benchmarked | ⏳ Integration Pending
