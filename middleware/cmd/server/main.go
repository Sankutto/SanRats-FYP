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

	"sanrats-middleware/internal/config"
	"sanrats-middleware/internal/events"
	"sanrats-middleware/internal/gateway"
	"sanrats-middleware/internal/observability"
	"sanrats-middleware/pkg/cache"
	"sanrats-middleware/pkg/database"
	"sanrats-middleware/pkg/logger"

	_ "sanrats-middleware/docs" // Import generated swagger docs
)

// @title           SanRats Middleware API
// @version         1.0
// @description     API Gateway and Policy Management for SanRats Multi-Tenant HR Platform
// @termsOfService  http://swagger.io/terms/

// @contact.name   SanRats API Support
// @contact.email  support@sanrats.com

// @license.name  Apache 2.0
// @license.url   http://www.apache.org/licenses/LICENSE-2.0.html

// @host      localhost:8080
// @BasePath  /

// @securityDefinitions.apikey BearerAuth
// @in header
// @name Authorization
// @description Type "Bearer" followed by a space and JWT token.

// @tag.name Tenants
// @tag.description Tenant management operations
// @tag.name Policies
// @tag.description Policy template and version management
// @tag.name Policy Bindings
// @tag.description Policy to endpoint binding management
// @tag.name Health
// @tag.description Health check endpoints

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

    // Initialize event consumer
    eventConsumer := events.NewEventConsumer(redisClient.GetClient(), logger.GetLogger())
    tenantHandler := events.NewTenantEventHandler(db)
    
    // Register event handlers
    eventConsumer.RegisterHandler(events.EventTypeTenantCreated, tenantHandler.HandleTenantCreated)
    eventConsumer.RegisterHandler(events.EventTypeTenantUpdated, tenantHandler.HandleTenantUpdated)
    eventConsumer.RegisterHandler(events.EventTypeTenantDeleted, tenantHandler.HandleTenantDeleted)
    
    // Start event consumer in background
    eventCtx, eventCancel := context.WithCancel(context.Background())
    defer eventCancel()
    go func() {
        channel := "sanrats:tenant:events"
        logger.Info("Starting event consumer", "channel", channel)
        if err := eventConsumer.Start(eventCtx, channel); err != nil && err != context.Canceled {
            logger.Error("Event consumer stopped with error", "error", err)
        }
    }()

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

    // Cancel event consumer
    eventCancel()

    ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
    defer cancel()

    if err := srv.Shutdown(ctx); err != nil {
        logger.Fatal("Server forced to shutdown", "error", err)
    }

    logger.Info("Server exited successfully")
}
