package gateway

import (
    "github.com/gin-gonic/gin"
    "github.com/Sankutto/san-rats/middleware/internal/config"
    "github.com/Sankutto/san-rats/middleware/pkg/cache"
    "gorm.io/gorm"
)

func ProxyHandler(cfg *config.Config, db *gorm.DB, redis *cache.RedisClient) gin.HandlerFunc {
    return func(c *gin.Context) {
        // This is where EKRP logic will be implemented
        // For now, simple pass-through to backend

        tenantID := c.GetString("tenant_id")
        path := c.Param("path")

        // TODO: Implement Extension-Key Resolution Protocol
        // 1. Extract extension point from path
        // 2. Query Redis cache for tenant customization
        // 3. If cache miss, query database
        // 4. Apply policy enforcement
        // 5. Route to custom service OR default backend
        // 6. Log audit trail

        c.JSON(200, gin.H{
            "message":   "Proxy handler",
            "tenant_id": tenantID,
            "path":      path,
        })
    }
}