package gateway

import (
    "context"
    "fmt"
    "time"

    "sanrats-middleware/internal/models"
    "sanrats-middleware/pkg/cache"
)

// RateLimiter handles rate limiting using token bucket algorithm
type RateLimiter struct {
    cache *cache.RedisClient
}

// NewRateLimiter creates a new rate limiter
func NewRateLimiter(cache *cache.RedisClient) *RateLimiter {
    return &RateLimiter{
        cache: cache,
    }
}

// CheckLimit checks if request is within rate limit
func (rl *RateLimiter) CheckLimit(ctx context.Context, key string, rule *models.RateLimitRule) (bool, error) {
    if rule == nil {
        return true, nil
    }

    redisKey := RateLimitCachePrefix + key
    
    // Get current count
    countStr, err := rl.cache.Get(ctx, redisKey)
    if err != nil && err.Error() != "redis: nil" {
        return false, err
    }

    var count int
    if countStr != "" {
        fmt.Sscanf(countStr, "%d", &count)
    }

    // Check if limit exceeded
    if count >= rule.RequestLimit {
        return false, nil
    }

    // Increment counter
    count++
    
    // Set with expiration
    ttl := time.Duration(rule.WindowSize) * time.Second
    if err := rl.cache.Set(ctx, redisKey, fmt.Sprintf("%d", count), ttl); err != nil {
        return false, err
    }

    return true, nil
}

// GetRemainingRequests returns remaining requests in current window
func (rl *RateLimiter) GetRemainingRequests(ctx context.Context, key string, rule *models.RateLimitRule) (int, error) {
    if rule == nil {
        return -1, nil // Unlimited
    }

    redisKey := RateLimitCachePrefix + key
    countStr, err := rl.cache.Get(ctx, redisKey)
    if err != nil && err.Error() != "redis: nil" {
        return 0, err
    }

    var count int
    if countStr != "" {
        fmt.Sscanf(countStr, "%d", &count)
    }

    remaining := rule.RequestLimit - count
    if remaining < 0 {
        remaining = 0
    }

    return remaining, nil
}

// ResetLimit resets rate limit for a key
func (rl *RateLimiter) ResetLimit(ctx context.Context, key string) error {
    redisKey := RateLimitCachePrefix + key
    return rl.cache.Delete(ctx, redisKey)
}
