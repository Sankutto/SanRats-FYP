package main

import (
    "context"
    "fmt"
    "log"
    "net/http"
    "os"
    "os/signal"
    "syscall"
    "time"

    "github.com/Sankutto/san-rats/middleware/internal/config"
    "github.com/Sankutto/san-rats/middleware/internal/gateway"
    "github.com/Sankutto/san-rats/middleware/internal/observability"
    "github.com/Sankutto/san-rats/middleware/pkg/cache"
    "github.com/Sankutto/san-rats/middleware/pkg/database"
    "github.com/Sankutto/san-rats/middleware/pkg/logger"
)

func main() {
    // Initialize logger
    if err := logger.InitLogger(); err != nil {
        log.Fatalf("Failed to initialize logger: %v", err)
    }
    defer logger.Sync()

    // Load configuration
    cfg, err := config.LoadConfig()
    if err != nil {
        logger.Fatal("Failed to load configuration", "error", err)
    }

    // Initialize database
    db, err := database.NewPostgresConnection(cfg.Database)
    if err != nil {
        logger.Fatal("Failed to connect to database", "error", err)
    }
    logger.Info("Database connection established")

    // Run migrations
    if err := database.RunMigrations(db); err != nil {
        logger.Fatal("Failed to run migrations", "error", err)
    }

    // Initialize Redis cache
    redisClient, err := cache.NewRedisClient(cfg.Redis)
    if err != nil {
        logger.Fatal("Failed to connect to Redis", "error", err)
    }
    defer redisClient.Close()
    logger.Info("Redis connection established")

    // Initialize observability (metrics, tracing)
    if err := observability.InitMetrics(); err != nil {
        logger.Fatal("Failed to initialize metrics", "error", err)
    }

    // Initialize router with all middleware components
    router := gateway.SetupRouter(cfg, db, redisClient)

    // Create HTTP server
    srv := &http.Server{
        Addr:         fmt.Sprintf(":%d", cfg.Server.Port),
        Handler:      router,
        ReadTimeout:  time.Duration(cfg.Server.ReadTimeout) * time.Second,
        WriteTimeout: time.Duration(cfg.Server.WriteTimeout) * time.Second,
        IdleTimeout:  time.Duration(cfg.Server.IdleTimeout) * time.Second,
    }

    // Start server in goroutine
    go func() {
        logger.Info("Starting Middleware CCP server", "port", cfg.Server.Port)
        if err := srv.ListenAndServe(); err != nil && err != http.ErrServerClosed {
            logger.Fatal("Failed to start server", "error", err)
        }
    }()

    // Graceful shutdown
    quit := make(chan os.Signal, 1)
    signal.Notify(quit, syscall.SIGINT, syscall.SIGTERM)
    <-quit

    logger.Info("Shutting down server...")

    ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
    defer cancel()

    if err := srv.Shutdown(ctx); err != nil {
        logger.Fatal("Server forced to shutdown", "error", err)
    }

    logger.Info("Server exited successfully")
}