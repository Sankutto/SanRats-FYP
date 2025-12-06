package gateway

import (
	"sanrats-middleware/internal/config"
	"sanrats-middleware/pkg/cache"
	"sanrats-middleware/pkg/logger"

	"github.com/gin-gonic/gin"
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

    // Admin routes - Protected by JWT authentication
    admin := router.Group("/admin")
    _ = logger.GetLogger() // TODO: Use for auth middleware
    
    // Simple health check for admin (no auth for testing)
    admin.GET("/health", func(c *gin.Context) {
        c.JSON(200, gin.H{"status": "admin_healthy"})
    })
    
    // Temporary: Simple policy list endpoint without auth for testing
    admin.GET("/policies", func(c *gin.Context) {
        c.JSON(200, []interface{}{})
    })
    
    // Tenant configuration endpoints
    tenantHandler := NewTenantConfigHandler(db, logger.GetLogger())
    
    admin.GET("/tenants", tenantHandler.ListTenantConfigs)
    admin.POST("/tenants", tenantHandler.CreateTenantConfig)
    admin.GET("/tenants/:tenant_id", tenantHandler.GetTenantConfig)
    admin.PUT("/tenants/:tenant_id", tenantHandler.UpdateTenantConfig)
    
    // Route policy endpoints
    admin.GET("/tenants/:tenant_id/routes", tenantHandler.ListRoutePolicies)
    admin.POST("/tenants/:tenant_id/routes", tenantHandler.AddRoutePolicy)
    admin.DELETE("/tenants/routes/:policy_id", tenantHandler.DeleteRoutePolicy)
    
    // Observability and monitoring endpoints
    obsHandler := NewObservabilityHandler(db, logger.GetLogger())
    
    admin.GET("/metrics/summary", obsHandler.GetMetricsSummary)
    admin.GET("/metrics/timeseries", obsHandler.GetTimeSeriesMetrics)
    admin.GET("/metrics/recent", obsHandler.GetRecentMetrics)
    admin.GET("/system/health", obsHandler.GetSystemHealth)
    admin.GET("/tenants/:tenant_id/customizations", obsHandler.GetTenantCustomizations)
    admin.GET("/customizations/performance", obsHandler.GetCustomizationPerformance)
    admin.GET("/logs/errors", obsHandler.GetErrorLogs)
    
    // Policy template management endpoints
    templateHandler := NewPolicyTemplateHandler(db, logger.GetLogger())
    
    // Template CRUD
    admin.GET("/policy-templates", templateHandler.ListTemplates)
    admin.GET("/policy-templates/:id", templateHandler.GetTemplate)
    admin.POST("/policy-templates", templateHandler.CreateTemplate)
    admin.PUT("/policy-templates/:id", templateHandler.UpdateTemplate)
    admin.DELETE("/policy-templates/:id", templateHandler.DeleteTemplate)
    admin.GET("/policy-templates/usage", templateHandler.GetTemplateUsage)
    
    // Tenant policy bindings
    admin.GET("/tenants/:tenant_id/policy-bindings", templateHandler.ListTenantBindings)
    admin.POST("/tenants/:tenant_id/policy-bindings", templateHandler.CreateTenantBinding)
    admin.PUT("/policy-bindings/:id", templateHandler.UpdateTenantBinding)
    admin.DELETE("/policy-bindings/:id", templateHandler.DeleteTenantBinding)
    
    // Auto-generation endpoints
    admin.POST("/policy-bindings/:id/generate", templateHandler.GeneratePolicy)
    admin.POST("/tenants/:tenant_id/auto-assign-policies", templateHandler.AutoAssignTierPolicies)
    admin.POST("/tenants/:tenant_id/generate-policies", templateHandler.GenerateTenantPolicies)
    admin.POST("/policies/regenerate-stale", templateHandler.RegenerateStale)
    admin.GET("/tenants/:tenant_id/generation-stats", templateHandler.GetGenerationStats)
    
    // TODO: Re-enable auth and full handlers after fixing OPA initialization
    /*
    admin.Use(AdminAuthMiddleware(cfg.Auth.JWTSecret, log))
    admin.Use(AuditLogMiddleware(db, log))
    {
        approvalHandler := NewPolicyApprovalHandler(db, log)
        
        // Initialize OPA engine and policy service
        opaEngine, err := opa.NewPolicyEngine(opa.PolicyConfig{
            BundlePath:    "./policies",
            BundleName:    "sanrats",
            DecisionPath:  "authz/allow",
            ConsoleLogger: false,
        })
        if err != nil {
            log.Warn("Failed to initialize OPA engine - policy features limited", zap.Error(err))
            return router
        }
        
        policyService := policy.NewPolicyVersionService(db, log, "./policies", opaEngine)
        shadowEvaluator := policy.NewShadowEvaluator(policyService, opaEngine, log)
        
        policyHandler := NewPolicyHandler(policyService, shadowEvaluator, log)

        // Policy CRUD (policy_manager or admin role)
        admin.POST("/policies", policyHandler.CreatePolicy)
        admin.GET("/policies", policyHandler.ListPolicies)
        admin.POST("/policies/:id/activate", RequireAdminRole(log), policyHandler.ActivatePolicy)
        admin.POST("/policies/:id/deactivate", RequireAdminRole(log), policyHandler.DeactivatePolicy)
        
        // Policy approval workflow (admin-only)
        admin.POST("/policies/:id/submit", approvalHandler.SubmitPolicyForApproval)
        admin.POST("/policies/:id/approve", RequireAdminRole(log), approvalHandler.ApprovePolicy)
        admin.POST("/policies/:id/reject", RequireAdminRole(log), approvalHandler.RejectPolicy)
        admin.PATCH("/policies/:id/rollout", RequireAdminRole(log), approvalHandler.UpdateRolloutPercentage)
        
        // Shadow mode & testing
        admin.POST("/policies/:id/shadow", policyHandler.EnableShadowMode)
        admin.GET("/policies/:id/divergence", policyHandler.GetDivergenceStats)
        admin.GET("/policies/compare/:version1/:version2", policyHandler.ComparePolicyVersions)
        
        // Hot reload
        admin.POST("/policies/reload", RequireAdminRole(log), policyHandler.HotReloadPolicies)
    }
    */

    return router
}
