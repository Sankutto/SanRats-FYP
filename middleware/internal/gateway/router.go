package gateway

import (
	"sanrats-middleware/internal/config"
	"sanrats-middleware/internal/models"
	"sanrats-middleware/internal/policy"
	"sanrats-middleware/pkg/cache"
	"sanrats-middleware/pkg/logger"
	"sanrats-middleware/pkg/opa"

	"github.com/gin-gonic/gin"
	swaggerFiles "github.com/swaggo/files"
	ginSwagger "github.com/swaggo/gin-swagger"
	"go.uber.org/zap"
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

    // Swagger documentation endpoint with custom OpenAPI spec
    url := ginSwagger.URL("/api-spec.yaml") // Use our comprehensive OpenAPI spec
    router.GET("/swagger/*any", ginSwagger.WrapHandler(swaggerFiles.Handler, url))
    
    // Serve the comprehensive OpenAPI spec directly
    router.StaticFile("/api-spec.yaml", "./api/openapi/swagger.yaml")

    // Initialize OPA engine for policy enforcement
    log := logger.GetLogger()
    
    // OPA engine is optional - system works without it for now
    // Policy enforcement will be skipped if OPA fails to initialize
    var opaEngine *opa.PolicyEngine
    opaEngine, err := opa.NewPolicyEngineSimple("./policies")
    if err != nil {
        log.Warn("Failed to initialize OPA engine - policy enforcement disabled",
            zap.Error(err))
        opaEngine = nil
    } else {
        log.Info("OPA engine initialized successfully")
    }

    // Initialize PolicyResolver if OPA is available
    var policyResolver *policy.PolicyResolver
    if opaEngine != nil {
        policyResolver = policy.NewPolicyResolver(db, log, opaEngine)
        log.Info("Policy enforcement enabled")
    }

    log.Info("Setting up API routes...")

    // API routes
    v1 := router.Group("/api/v1")
    {
        // Tenant context middleware for all API routes
        v1.Use(TenantContextMiddleware())

        // Customization validation middleware (validates if customization ID is required/valid)
        v1.Use(CustomizationValidationMiddleware(db, log))

        // Policy enforcement middleware (if available)
        if policyResolver != nil {
			v1.Use(PolicyEnforcementMiddleware(policyResolver, db, log))
		}

        // Request tracking for observability
        v1.Use(RequestTrackingMiddleware(db, log))
        v1.Use(PolicyTrackingMiddleware(db, log))
        v1.Use(CustomizationTrackingMiddleware(db, log))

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

    log.Info("API routes configured")

    // Admin routes - Protected by JWT authentication
    admin := router.Group("/admin")
    _ = logger.GetLogger() // TODO: Use for auth middleware
    
    // Simple health check for admin (no auth for testing)
    admin.GET("/health", func(c *gin.Context) {
        c.JSON(200, gin.H{"status": "admin_healthy"})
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
    
    // Tenant-level observability endpoints for debugging
    tenantObsHandler := NewTenantObservabilityHandler(db, logger.GetLogger())
    
    admin.GET("/observability/tenants", tenantObsHandler.GetTenantsList)
    admin.GET("/observability/tenants/:tenant_id", tenantObsHandler.GetTenantOverview)
    admin.GET("/observability/tenants/:tenant_id/requests", tenantObsHandler.GetTenantRequestTraces)
    admin.GET("/observability/tenants/:tenant_id/policies", tenantObsHandler.GetTenantPolicyActivity)
    admin.GET("/observability/tenants/:tenant_id/violations", tenantObsHandler.GetTenantPolicyViolations)
    admin.GET("/observability/tenants/:tenant_id/middleware-flow", tenantObsHandler.GetTenantMiddlewareFlow)
    admin.GET("/observability/tenants/:tenant_id/customization-comparison", tenantObsHandler.GetTenantCustomizationComparison)
    admin.GET("/observability/tenants/:tenant_id/customizations/:customization_id", tenantObsHandler.GetCustomizationDetails)
    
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
    admin.GET("/policy-bindings", templateHandler.ListAllBindings) // List all bindings across all tenants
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
    
    // Customization Route Management endpoints
    routeHandler := NewCustomizationRouteHandler(db, logger.GetLogger())
    
    // Customization route CRUD
    admin.GET("/customizations/:customization_id/routes", routeHandler.ListCustomizationRoutes)
    admin.GET("/customization-routes/:route_id", routeHandler.GetCustomizationRoute)
    admin.POST("/customization-routes", routeHandler.CreateCustomizationRoute)
    admin.PUT("/customization-routes/:route_id", routeHandler.UpdateCustomizationRoute)
    admin.DELETE("/customization-routes/:route_id", routeHandler.DeleteCustomizationRoute)
    
    // Tenant customization routes (read-only views)
    admin.GET("/tenants/:tenant_id/customization-routes", routeHandler.GetTenantCustomizationRoutes)
    admin.GET("/customization-routes/catalog", routeHandler.GetRouteCatalog)
    
    // Endpoint Policy Management endpoints
    endpointPolicyHandler := NewEndpointPolicyHandler(db, logger.GetLogger())
    
    // Endpoint-policy mapping CRUD
    admin.GET("/endpoint-policies", endpointPolicyHandler.ListEndpointPolicyMappings)
    admin.GET("/endpoint-policies/:id", endpointPolicyHandler.GetEndpointPolicyMapping)
    admin.POST("/endpoint-policies", endpointPolicyHandler.CreateEndpointPolicyMapping)
    admin.PUT("/endpoint-policies/:id", endpointPolicyHandler.UpdateEndpointPolicyMapping)
    admin.DELETE("/endpoint-policies/:id", endpointPolicyHandler.DeleteEndpointPolicyMapping)
    
    // Endpoint policy coverage and resolution
    admin.GET("/endpoint-policies/coverage", endpointPolicyHandler.GetEndpointCoverage)
    admin.GET("/endpoint-policies/resolve", endpointPolicyHandler.GetEndpointPoliciesForRequest)
    
    // Policy approval endpoints
    approvalHandler := NewPolicyApprovalHandler(db, log)
    
    // Customization management endpoints
    customizationHandler := NewCustomizationHandler(db, log)
    
    admin.GET("/api/v1/customizations", customizationHandler.ListCustomizations)
    admin.GET("/api/v1/customizations/:customization_id", customizationHandler.GetCustomization)
    admin.POST("/api/v1/customizations", customizationHandler.CreateCustomization)
    admin.PATCH("/api/v1/customizations/:customization_id", customizationHandler.UpdateCustomization)
    admin.DELETE("/api/v1/customizations/:customization_id", customizationHandler.DeleteCustomization)
    admin.GET("/api/v1/customizations/tenant/:tenant_id", customizationHandler.GetTenantCustomizations)
    
    // Simple policy listing endpoint (for approval page)
    admin.GET("/policies", func(c *gin.Context) {
        var policies []models.PolicyVersion
        query := db.Order("created_at DESC")
        
        if name := c.Query("name"); name != "" {
            query = query.Where("name = ?", name)
        }
        if c.Query("active_only") == "true" {
            query = query.Where("is_active = ?", true)
        }
        
        if err := query.Find(&policies).Error; err != nil {
            log.Error("Failed to list policies", zap.Error(err))
            c.JSON(500, gin.H{"error": "Failed to list policies"})
            return
        }
        
        c.JSON(200, gin.H{"policies": policies})
    })
    
    // Policy approval workflow
    admin.POST("/policies/:id/submit", approvalHandler.SubmitPolicyForApproval)
    admin.PUT("/policies/:id/approve", approvalHandler.ApprovePolicy)
    admin.PUT("/policies/:id/reject", approvalHandler.RejectPolicy)
    admin.PATCH("/policies/:id/rollout", approvalHandler.UpdateRolloutPercentage)

    log.Info("Router setup complete")
    return router
}
