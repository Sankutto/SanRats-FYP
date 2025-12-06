# Database Simplification Plan

## Current Database Schema Analysis

### Tables Overview (18 migrations):
1. **backend_versioning** - Backend service versions
2. **schema_versions** - API schema versions  
3. **tenant_version_configs** - Tenant version preferences
4. **policy_versions** - Policy versions/history
5. **version_negotiation** - Version negotiation logs
6. **breaking_change_rules** - Breaking change detection rules
7. **rule_violations** - Breaking change violations
8. **customization_version_bindings** - Customization-version mapping
9. **version_mismatches** - Version mismatch tracking
10. **policy_violations** - Policy violation logs
11. **customization_requirements** - Customization requirements
12. **audit_logs** - Audit trail
13. **policy_approval** - Policy approval workflow
14. **tenant_configs** - Tenant configuration ⭐ CORE
15. **tenant_route_policies** - Route-level policies
16. **tenant_customizations** - Customization definitions ⭐ CORE
17. **metrics_logs** - Observability metrics ⭐ CORE
18. **system_health** - Health monitoring
19. **policy_templates** - Policy templates
20. **tenant_policy_bindings** - Tenant-policy bindings
21. **policy_generation_logs** - Policy generation history
22. **endpoint_version_requirements** - Endpoint version requirements
23. **policy_resolution_logs** - Policy resolution logs
24. **routes** - Route configuration ⭐ CORE
25. **backends** - Backend service definitions ⭐ CORE

## Simplification Strategy

### Phase 1: Core Tables (Keep These)
Essential for basic functionality:
1. **tenant_configs** - Tenant settings
2. **routes** - Route definitions
3. **backends** - Backend services
4. **metrics_logs** - Observability
5. **tenant_customizations** - Customizations

### Phase 2: Feature Tables (Optional - Can be removed/simplified)
Complex features that may not be needed:
- Policy management (5 tables) → Can use simplified OPA policies
- Version negotiation (6 tables) → Can simplify to single version field
- Breaking change detection (2 tables) → Can remove if not using
- Audit logs (1 table) → Can merge with metrics_logs
- System health (1 table) → Can use external monitoring

### Phase 3: Proposed Simplified Schema

**Keep Only:**
1. `tenants` - Basic tenant info
2. `routes` - Route configuration  
3. `backends` - Backend services
4. `customizations` - Customization definitions
5. `request_logs` - Combined metrics + audit

Total: **5 tables instead of 25+**

## Benefits of Simplification

✅ Easier to understand and maintain
✅ Faster queries (less joins)
✅ Simpler migrations
✅ Better performance
✅ Easier testing
✅ Reduced complexity

## Questions for User

1. Do you need policy management features? (OPA already handles this)
2. Do you need version negotiation? (Can use simple version header)
3. Do you need breaking change detection? (Can use API version deprecation)
4. Do you need separate audit logs? (Can track in metrics_logs)
5. Which features are critical for your use case?

---

**Recommendation:** Start with 5 core tables and add features incrementally as needed.
