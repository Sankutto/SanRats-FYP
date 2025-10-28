package gateway

import (
    "context"
    "fmt"
    "net/http"
    "net/url"
    "sync"
    "sync/atomic"
    "time"
)

// Backend represents a backend server
type Backend struct {
    URL         *url.URL
    Alive       bool
    mu          sync.RWMutex
    Connections int32
}

// LoadBalancer handles load balancing across multiple backends
type LoadBalancer struct {
    Backends      []*Backend
    Current       uint64
    Strategy      string
    HealthChecker *HealthChecker
}

// NewLoadBalancer creates a new load balancer
func NewLoadBalancer(backendURLs []string, strategy string) (*LoadBalancer, error) {
    backends := make([]*Backend, 0, len(backendURLs))
    
    for _, backendURL := range backendURLs {
        parsedURL, err := url.Parse(backendURL)
        if err != nil {
            return nil, fmt.Errorf("invalid backend URL %s: %w", backendURL, err)
        }
        
        backends = append(backends, &Backend{
            URL:   parsedURL,
            Alive: true,
        })
    }

    lb := &LoadBalancer{
        Backends: backends,
        Strategy: strategy,
    }

    // Initialize health checker
    lb.HealthChecker = NewHealthChecker(lb)
    go lb.HealthChecker.Start()

    return lb, nil
}

// GetNextBackend returns next backend based on strategy
func (lb *LoadBalancer) GetNextBackend() (*Backend, error) {
    switch lb.Strategy {
    case "ROUND_ROBIN":
        return lb.roundRobin()
    case "LEAST_CONN":
        return lb.leastConnections()
    case "IP_HASH":
        return lb.roundRobin() // Fallback to round robin
    default:
        return lb.roundRobin()
    }
}

// roundRobin implements round-robin load balancing
func (lb *LoadBalancer) roundRobin() (*Backend, error) {
    n := len(lb.Backends)
    if n == 0 {
        return nil, fmt.Errorf("no backends available")
    }

    // Try up to n times to find an alive backend
    for i := 0; i < n; i++ {
        idx := atomic.AddUint64(&lb.Current, 1) % uint64(n)
        backend := lb.Backends[idx]
        
        if backend.IsAlive() {
            return backend, nil
        }
    }

    return nil, fmt.Errorf("no healthy backends available")
}

// leastConnections implements least connections load balancing
func (lb *LoadBalancer) leastConnections() (*Backend, error) {
    var selected *Backend
    minConn := int32(^uint32(0) >> 1) // Max int32

    for _, backend := range lb.Backends {
        if backend.IsAlive() {
            connections := atomic.LoadInt32(&backend.Connections)
            if connections < minConn {
                minConn = connections
                selected = backend
            }
        }
    }

    if selected == nil {
        return nil, fmt.Errorf("no healthy backends available")
    }

    return selected, nil
}

// Backend methods
func (b *Backend) SetAlive(alive bool) {
    b.mu.Lock()
    b.Alive = alive
    b.mu.Unlock()
}

func (b *Backend) IsAlive() bool {
    b.mu.RLock()
    alive := b.Alive
    b.mu.RUnlock()
    return alive
}

func (b *Backend) IncrementConnections() {
    atomic.AddInt32(&b.Connections, 1)
}

func (b *Backend) DecrementConnections() {
    atomic.AddInt32(&b.Connections, -1)
}

// HealthChecker performs health checks on backends
type HealthChecker struct {
    LoadBalancer *LoadBalancer
    Interval     time.Duration
    Timeout      time.Duration
    Path         string
}

// NewHealthChecker creates a new health checker
func NewHealthChecker(lb *LoadBalancer) *HealthChecker {
    return &HealthChecker{
        LoadBalancer: lb,
        Interval:     10 * time.Second,
        Timeout:      5 * time.Second,
        Path:         "/health",
    }
}

// Start begins health checking
func (hc *HealthChecker) Start() {
    ticker := time.NewTicker(hc.Interval)
    defer ticker.Stop()

    for range ticker.C {
        hc.CheckAll()
    }
}

// CheckAll checks health of all backends
func (hc *HealthChecker) CheckAll() {
    for _, backend := range hc.LoadBalancer.Backends {
        go hc.CheckBackend(backend)
    }
}

// CheckBackend checks health of a single backend
func (hc *HealthChecker) CheckBackend(backend *Backend) {
    ctx, cancel := context.WithTimeout(context.Background(), hc.Timeout)
    defer cancel()

    healthURL := backend.URL.String() + hc.Path
    req, err := http.NewRequestWithContext(ctx, "GET", healthURL, nil)
    if err != nil {
        backend.SetAlive(false)
        return
    }

    client := &http.Client{Timeout: hc.Timeout}
    resp, err := client.Do(req)
    
    if err != nil || resp.StatusCode != http.StatusOK {
        backend.SetAlive(false)
        return
    }
    defer resp.Body.Close()

    backend.SetAlive(true)
}
