package gateway

import (
    "github.com/gin-gonic/gin"
    "github.com/Sankutto/san-rats/middleware/internal/config"
    "github.com/Sankutto/san-rats/middleware/pkg/cache"
    "gorm.io/gorm"
)

func SetupRouter(cfg *config.Config, db *gorm.DB, redis *cache.RedisClient) *gin.Engine {
    // Set gin mode
    if cfg.Server.Environment == "production" {
        gin.SetMode(gin.ReleaseMode)
    }

    router := gin.New()

    // Global middleware
    router.Use(gin.Recovery())
    router.Use(LoggerMiddleware())
    router.Use(CORSMiddleware())

    // Health check
    router.GET("/health", func(c *gin.Context) {
        c.JSON(200, gin.H{"status": "healthy"})
    })

    // API routes
    v1 := router.Group("/api/v1")
    {
        // Tenant context middleware for all API routes
        v1.Use(TenantContextMiddleware())

        // Extension Point Registry routes
        v1.GET("/extension-points", func(c *gin.Context) {
            c.JSON(200, gin.H{"message": "List extension points"})
        })

        // Customization binding routes
        v1.GET("/customizations", func(c *gin.Context) {
            c.JSON(200, gin.H{"message": "List customizations"})
        })

        // Proxy routes - This is where EKRP happens
        v1.Any("/proxy/*path", ProxyHandler(cfg, db, redis))
    }

    return router
}