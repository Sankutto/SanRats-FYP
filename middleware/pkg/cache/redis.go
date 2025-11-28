package cache

import (
	"context"
	"fmt"
	"time"

	"sanrats-middleware/internal/config"

	"github.com/go-redis/redis/v8"
)

type RedisClient struct {
    client   *redis.Client
    cacheTTL time.Duration
}

func NewRedisClient(cfg config.RedisConfig) (*RedisClient, error) {
    client := redis.NewClient(&redis.Options{
        Addr:         fmt.Sprintf("%s:%d", cfg.Host, cfg.Port),
        Password:     cfg.Password,
        DB:           cfg.DB,
        PoolSize:     cfg.PoolSize,
        MinIdleConns: cfg.MinIdleConns,
    })

    ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
    defer cancel()

    if err := client.Ping(ctx).Err(); err != nil {
        return nil, fmt.Errorf("failed to connect to Redis: %w", err)
    }

    return &RedisClient{
        client:   client,
        cacheTTL: time.Duration(cfg.CacheTTL) * time.Second,
    }, nil
}

func (r *RedisClient) Get(ctx context.Context, key string) (string, error) {
    return r.client.Get(ctx, key).Result()
}

func (r *RedisClient) Set(ctx context.Context, key string, value interface{}, ttl time.Duration) error {
    if ttl == 0 {
        ttl = r.cacheTTL
    }
    return r.client.Set(ctx, key, value, ttl).Err()
}

func (r *RedisClient) Delete(ctx context.Context, keys ...string) error {
    return r.client.Del(ctx, keys...).Err()
}

func (r *RedisClient) Exists(ctx context.Context, key string) (bool, error) {
    result, err := r.client.Exists(ctx, key).Result()
    return result > 0, err
}

func (r *RedisClient) Close() error {
    return r.client.Close()
}

// GetClient returns the underlying Redis client
func (r *RedisClient) GetClient() *redis.Client {
    return r.client
}

// RedisCache is an alias for RedisClient for backward compatibility
type RedisCache = RedisClient
