package gateway

import (
    "sync"
    "time"

    "sanrats-middleware/internal/models"
    "sanrats-middleware/pkg/cache"
    "gorm.io/gorm"
)

const (
    RoutesCacheKey       = "gateway:routes"
    RateLimitCachePrefix = "ratelimit:"
    RoutesCacheTTL       = 5 * time.Minute
)

// GatewayConfig holds gateway configuration and dependencies
type GatewayConfig struct {
    DB                *gorm.DB
    Cache             *cache.RedisClient
    Routes            map[string]*models.Route
    RateLimitRules    map[string]*models.RateLimitRule
    LoadBalancers     map[string]*LoadBalancer
    mu                sync.RWMutex
    DefaultBackend    string
    MaxRequestSize    int64
    RequestTimeout    time.Duration
}

// NewGatewayConfig creates a new gateway configuration
func NewGatewayConfig(db *gorm.DB, redisClient *cache.RedisClient, defaultBackend string) *GatewayConfig {
    gc := &GatewayConfig{
        DB:             db,
        Cache:          redisClient,
        Routes:         make(map[string]*models.Route),
        RateLimitRules: make(map[string]*models.RateLimitRule),
        LoadBalancers:  make(map[string]*LoadBalancer),
        DefaultBackend: defaultBackend,
        MaxRequestSize: 10 * 1024 * 1024, // 10MB
        RequestTimeout: 30 * time.Second,
    }

    // Load initial configuration
    gc.LoadRoutes()
    gc.LoadRateLimitRules()

    // Start background refresh
    go gc.refreshConfigPeriodically()

    return gc
}

// LoadRoutes loads routes from database
func (gc *GatewayConfig) LoadRoutes() error {
    gc.mu.Lock()
    defer gc.mu.Unlock()

    var routes []models.Route
    if err := gc.DB.Where("is_active = ?", true).Order("priority DESC").Find(&routes).Error; err != nil {
        return err
    }

    gc.Routes = make(map[string]*models.Route)
    for i := range routes {
        key := routeKey(routes[i].Method, routes[i].Path)
        gc.Routes[key] = &routes[i]
    }

    return nil
}

// LoadRateLimitRules loads rate limit rules from database
func (gc *GatewayConfig) LoadRateLimitRules() error {
    gc.mu.Lock()
    defer gc.mu.Unlock()

    var rules []models.RateLimitRule
    if err := gc.DB.Where("is_active = ?", true).Find(&rules).Error; err != nil {
        return err
    }

    gc.RateLimitRules = make(map[string]*models.RateLimitRule)
    for i := range rules {
        gc.RateLimitRules[rules[i].Path] = &rules[i]
    }

    return nil
}

// GetRoute finds matching route for given method and path
func (gc *GatewayConfig) GetRoute(method, path string) *models.Route {
    gc.mu.RLock()
    defer gc.mu.RUnlock()

    // Exact match
    key := routeKey(method, path)
    if route, ok := gc.Routes[key]; ok {
        return route
    }

    // Try with ANY method
    key = routeKey("ANY", path)
    if route, ok := gc.Routes[key]; ok {
        return route
    }

    // Pattern matching (simple prefix matching)
    for _, route := range gc.Routes {
        if matchPath(route.Path, path) && (route.Method == method || route.Method == "ANY") {
            return route
        }
    }

    return nil
}

// GetRateLimitRule finds rate limit rule for path
func (gc *GatewayConfig) GetRateLimitRule(path string) *models.RateLimitRule {
    gc.mu.RLock()
    defer gc.mu.RUnlock()

    if rule, ok := gc.RateLimitRules[path]; ok {
        return rule
    }

    // Check for wildcard rules
    for rulePath, rule := range gc.RateLimitRules {
        if matchPath(rulePath, path) {
            return rule
        }
    }

    return nil
}

// refreshConfigPeriodically refreshes configuration from database
func (gc *GatewayConfig) refreshConfigPeriodically() {
    ticker := time.NewTicker(1 * time.Minute)
    defer ticker.Stop()

    for range ticker.C {
        gc.LoadRoutes()
        gc.LoadRateLimitRules()
    }
}

// Helper functions
func routeKey(method, path string) string {
    return method + ":" + path
}

func matchPath(pattern, path string) bool {
    // Simple wildcard matching
    // TODO: Implement more sophisticated path matching (regex, etc.)
    if pattern == path {
        return true
    }
    
    // Check for wildcard at end
    if len(pattern) > 0 && pattern[len(pattern)-1] == '*' {
        prefix := pattern[:len(pattern)-1]
        return len(path) >= len(prefix) && path[:len(prefix)] == prefix
    }
    
    return false
}
