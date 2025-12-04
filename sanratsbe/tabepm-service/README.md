# TABEPM Service

**Tenant-Aware Backend Extension Point Manager**

A Spring Boot microservice that manages tenant registrations, extension points, customizations, and bindings for a multi-tenant SaaS platform.

---

## Table of Contents

- [Overview](#overview)
- [Prerequisites](#prerequisites)
- [Project Structure](#project-structure)
- [Configuration](#configuration)
- [Running the Service](#running-the-service)
- [Testing](#testing)
- [API Documentation](#api-documentation)
- [Database](#database)
- [Troubleshooting](#troubleshooting)

---

## Overview

TABEPM Service provides:

- **Tenant Registry** - Manage multi-tenant organizations
- **Extension Points** - Define customization hooks in the system
- **Customizations** - Register external customization services
- **Bindings** - Link tenants to customizations at specific extension points
- **Resolution API** - Runtime lookup for middleware to find customizations
- **Frontend Config API** - Provide UI hints to frontend applications

### Architecture

```
┌─────────────┐     ┌─────────────┐     ┌─────────────────┐
│  Frontend   │────▶│  Middleware │────▶│  TABEPM Service │
│   (React)   │     │  (Port 8080)│     │   (Port 8085)   │
└─────────────┘     └─────────────┘     └─────────────────┘
                           │                     │
                           │                     ▼
                           │              ┌─────────────┐
                           │              │ PostgreSQL  │
                           │              │  (tabepm)   │
                           │              └─────────────┘
                           ▼
                    ┌─────────────┐
                    │Customization│
                    │  Services   │
                    └─────────────┘
```

---

## Prerequisites

| Requirement | Version | Required |
|-------------|---------|----------|
| Java JDK | 17+ | ✅ Yes |
| Maven | 3.8+ | ✅ Yes |
| PostgreSQL | 15+ | ✅ Yes |
| Redis | 7+ | ⚠️ Optional |

### Quick Check

```bash
# Check Java
java -version   # Should show 17+

# Check Maven
mvn -version    # Should show 3.8+

# Check PostgreSQL
psql --version  # Should show 15+

# Check Redis (optional)
redis-cli ping  # Should return PONG
```

---

## Project Structure

```
tabepm-service/
├── pom.xml                          # Maven configuration
├── README.md                        # This file
├── src/
│   ├── main/
│   │   ├── java/com/sanrats/tabepm/
│   │   │   ├── TabepmApplication.java    # Main entry point
│   │   │   ├── config/                   # Configuration classes
│   │   │   │   ├── SecurityConfig.java
│   │   │   │   ├── CacheConfig.java
│   │   │   │   └── WebClientConfig.java
│   │   │   ├── controller/               # REST controllers
│   │   │   │   ├── TenantController.java
│   │   │   │   ├── ExtensionPointController.java
│   │   │   │   ├── CustomizationController.java
│   │   │   │   ├── BindingController.java
│   │   │   │   ├── ResolutionController.java
│   │   │   │   ├── TenantConfigController.java
│   │   │   │   ├── HealthController.java
│   │   │   │   └── AdminController.java
│   │   │   ├── dto/                      # Data Transfer Objects
│   │   │   ├── entity/                   # JPA Entities
│   │   │   ├── exception/                # Exception handling
│   │   │   ├── repository/               # Spring Data repositories
│   │   │   └── service/                  # Business logic
│   │   └── resources/
│   │       ├── application.yml           # Main configuration
│   │       └── db/migration/             # Flyway migrations
│   └── test/
│       ├── java/com/sanrats/tabepm/
│       │   ├── service/                  # Unit tests
│       │   └── controller/               # Integration tests
│       └── resources/
│           └── application-test.yml      # Test configuration
```

---

## Configuration

### Database Configuration

Edit `src/main/resources/application.yml`:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/sanratsdb
    username: postgres
    password: your_password    # Change this
```

### Redis Configuration (Optional)

```yaml
spring:
  data:
    redis:
      host: localhost
      port: 6379
```

> **Note:** If Redis is not available, the service will still work but without caching benefits.

### Key Configuration Properties

| Property | Default | Description |
|----------|---------|-------------|
| `server.port` | 8085 | Service port |
| `spring.datasource.url` | localhost:5432/sanratsdb | Database URL |
| `spring.data.redis.host` | localhost | Redis host |
| `middleware.url` | http://localhost:8080 | Middleware URL for sync |
| `customization.health-check.enabled` | true | Enable health checks |
| `customization.health-check.interval-ms` | 60000 | Health check interval |

---

## Running the Service

### Option 1: Run with Maven (Development)

```bash
# Navigate to service directory
cd tabepm-service

# Run with default profile
mvn spring-boot:run

# Run with specific profile
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# Run with custom port
mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=9085"
```

### Option 2: Run without Tests (Faster Startup)

```bash
# Skip tests during build and run
mvn spring-boot:run -DskipTests

# Or build first, then run
mvn clean package -DskipTests
java -jar target/tabepm-service-1.0.0-SNAPSHOT.jar
```

### Option 3: Run as JAR (Production)

```bash
# Build the JAR
mvn clean package -DskipTests

# Run the JAR
java -jar target/tabepm-service-1.0.0-SNAPSHOT.jar

# Run with custom configuration
java -jar target/tabepm-service-1.0.0-SNAPSHOT.jar \
  --spring.datasource.password=prod_password \
  --server.port=8085

# Run with external config file
java -jar target/tabepm-service-1.0.0-SNAPSHOT.jar \
  --spring.config.location=file:/path/to/application.yml
```

### Option 4: Run with Docker (Coming in Phase 9)

```bash
# Build Docker image
docker build -t tabepm-service .

# Run container
docker run -p 8085:8085 tabepm-service
```

### Verify Service is Running

```bash
# Health check
curl http://localhost:8085/api/v1/health

# Expected response
{
  "status": "UP",
  "service": "tabepm-service",
  "timestamp": "2024-12-02T10:30:00"
}
```

### Access Points

| URL | Description |
|-----|-------------|
| http://localhost:8085/api/v1/health | Health check |
| http://localhost:8085/swagger-ui.html | Swagger UI |
| http://localhost:8085/api-docs | OpenAPI JSON |
| http://localhost:8085/actuator/health | Actuator health |

---

## Testing

### Test Types

| Type | Location | Purpose | Database |
|------|----------|---------|----------|
| Unit Tests | `src/test/.../service/` | Test business logic | Mocked |
| Integration Tests | `src/test/.../controller/` | Test HTTP endpoints | H2 in-memory |

### Run All Tests

```bash
# Run all tests
mvn test

# Run tests with verbose output
mvn test -X

# Run tests and generate report
mvn test surefire-report:report
# Report: target/site/surefire-report.html
```

### Run Specific Test Class

```bash
# Run single test class
mvn test -Dtest=TenantServiceTest
mvn test -Dtest=ValidationServiceTest
mvn test -Dtest=ResolutionServiceTest
mvn test -Dtest=ResolutionControllerIntegrationTest

# Run multiple test classes
mvn test -Dtest=TenantServiceTest,ValidationServiceTest

# Run tests matching pattern
mvn test -Dtest=*ServiceTest
```

### Run Specific Test Method

```bash
# Run single test method
mvn test -Dtest=TenantServiceTest#getTenant_WhenFound_ShouldReturnTenant

# Run multiple methods
mvn test -Dtest=TenantServiceTest#getTenant*
```

### Run Tests by Category

```bash
# Run only unit tests (fast)
mvn test -Dtest=*ServiceTest

# Run only integration tests
mvn test -Dtest=*IntegrationTest

# Run all tests in a package
mvn test -Dtest="com.sanrats.tabepm.service.*"
```

### Skip Tests

```bash
# Skip tests during build
mvn clean package -DskipTests

# Skip tests during install
mvn clean install -DskipTests

# Skip test compilation entirely
mvn clean package -Dmaven.test.skip=true
```

### Test with Coverage

```bash
# Run tests with JaCoCo coverage
mvn test jacoco:report
# Report: target/site/jacoco/index.html
```

### Run Tests in IDE

**IntelliJ IDEA:**
1. Right-click on `src/test/java` → Run 'All Tests'
2. Or right-click specific test class → Run

**VS Code:**
1. Install "Test Runner for Java" extension
2. Click the play button next to test methods

---

## Running Service Independently

### Standalone Mode (No Dependencies)

If you want to run TABEPM service without middleware or customization services:

```bash
# Start service
mvn spring-boot:run

# All APIs work except:
# - Health checks will show customizations as unhealthy
# - Sync to middleware will fail (logged but not blocking)
```

### With H2 Database (No PostgreSQL)

Create `application-h2.yml`:

```yaml
spring:
  datasource:
    url: jdbc:h2:mem:testdb;MODE=PostgreSQL
    username: sa
    password:
    driver-class-name: org.h2.Driver
  jpa:
    hibernate:
      ddl-auto: create-drop
  flyway:
    enabled: false
  h2:
    console:
      enabled: true
      path: /h2-console
```

Run with H2:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=h2
# Access H2 Console: http://localhost:8085/h2-console
```

### Without Redis

The service works without Redis. Caching will use in-memory simple cache:

```yaml
spring:
  cache:
    type: simple  # Instead of redis
  data:
    redis:
      repositories:
        enabled: false
```

---

## API Documentation

### Quick Reference

| Category | Endpoint | Method | Description |
|----------|----------|--------|-------------|
| **Health** | `/api/v1/health` | GET | Health check |
| **Tenants** | `/api/v1/tenants` | GET | List tenants |
| | `/api/v1/tenants/{id}` | GET | Get tenant |
| | `/api/v1/tenants` | POST | Create tenant |
| | `/api/v1/tenants/{id}` | PUT | Update tenant |
| | `/api/v1/tenants/{id}` | DELETE | Deactivate tenant |
| **Extension Points** | `/api/v1/extension-points` | GET | List extension points |
| | `/api/v1/extension-points/key/{key}` | GET | Get by key |
| **Customizations** | `/api/v1/customizations` | GET | List customizations |
| | `/api/v1/customizations/{id}/health` | GET | Check health |
| **Bindings** | `/api/v1/bindings` | GET | List bindings |
| | `/api/v1/bindings` | POST | Create binding |
| | `/api/v1/bindings/{id}` | DELETE | Delete binding |
| **Resolution** | `/api/v1/resolve` | GET | Resolve extension point |
| **Config** | `/api/v1/tenants/{id}/configurations` | GET | Frontend config |

### Resolution API (Most Important)

```bash
# Request
curl "http://localhost:8085/api/v1/resolve?tenantId=tenant_001&extensionPointKey=employee.validation.rules"

# Response - CUSTOM (binding exists)
{
  "type": "CUSTOM",
  "customizationId": "tech-employee-validation",
  "customizationEndpoint": "http://localhost:8090/api/v1/employee/validate",
  "timeoutMs": 3000,
  "retryCount": 1,
  "fallbackPolicy": "USE_DEFAULT",
  "healthy": true
}

# Response - DEFAULT (no binding)
{
  "type": "DEFAULT"
}
```

### Swagger UI

Access interactive API documentation at:
```
http://localhost:8085/swagger-ui.html
```

---

## Database

### Schema

The service uses PostgreSQL with schema `tabepm`:

```sql
-- Tables
tabepm.tenants              -- Tenant registry
tabepm.extension_points     -- Extension point definitions
tabepm.customizations       -- Customization service registry
tabepm.extension_bindings   -- Tenant-ExtensionPoint-Customization links
tabepm.users                -- User accounts
tabepm.audit_log            -- Audit trail
```

### Migrations

Flyway manages database migrations in `src/main/resources/db/migration/`:

```
V1__create_tabepm_schema.sql      -- Schema and tables
V2__seed_extension_points.sql     -- Extension point definitions
V3__seed_tenants.sql              -- Sample tenants
V4__seed_customizations.sql       -- Sample customizations
V5__seed_bindings.sql             -- Sample bindings
V6__seed_users.sql                -- Sample users
```

### Migration Commands

```bash
# Run migrations manually
mvn flyway:migrate

# Check migration status
mvn flyway:info

# Clean database (DANGER: Deletes all data)
mvn flyway:clean

# Repair migration history
mvn flyway:repair
```

### Seed Data

After migrations, the database contains:

| Entity | Count | Examples |
|--------|-------|----------|
| Tenants | 3 | TechCorp, Healthcare Inc, ManufacturingCo |
| Extension Points | 7 | employee.validation.rules, leave.balance.calculation |
| Customizations | 12 | tech-employee-validation, healthcare-leave-balance |
| Bindings | 12 | 4 per tenant |
| Users | 7 | admin, tenant admins |

---

## Troubleshooting

### Service Won't Start

**Error: Connection refused to PostgreSQL**
```
Solution:
1. Check PostgreSQL is running: pg_isready
2. Verify database exists: psql -l | grep sanratsdb
3. Check credentials in application.yml
```

**Error: Port 8085 already in use**
```bash
# Find process using port
lsof -i :8085

# Kill process
kill -9 <PID>

# Or run on different port
mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=9085"
```

**Error: Redis connection failed**
```
Solution: Redis is optional. Service will work without it.
Or start Redis: redis-server
```

### Tests Failing

**Error: No qualifying bean of type 'CacheManager'**
```
Solution: Tests use simple cache, not Redis. 
Check application-test.yml has: spring.cache.type=simple
```

**Error: Table not found**
```
Solution: Tests use H2 with auto-create. 
Check application-test.yml has: spring.jpa.hibernate.ddl-auto=create-drop
```

### API Errors

**404 Not Found**
```
Check:
1. URL is correct (case-sensitive)
2. Service is running on expected port
3. Resource ID exists in database
```

**400 Bad Request - Validation Error**
```
Check response body for validation messages:
{
  "error": {
    "validationErrors": ["Binding already exists..."]
  }
}
```

### Database Issues

**No data returned**
```sql
-- Check if data exists
SELECT COUNT(*) FROM tabepm.tenants;
SELECT COUNT(*) FROM tabepm.extension_bindings;

-- If empty, re-run migrations
mvn flyway:clean flyway:migrate
```

### Logging

Enable debug logging:

```yaml
logging:
  level:
    com.sanrats.tabepm: DEBUG
    org.hibernate.SQL: DEBUG
    org.springframework.web: DEBUG
```

Or via command line:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments="--logging.level.com.sanrats.tabepm=DEBUG"
```

---

## Quick Commands Reference

```bash
# === BUILD ===
mvn clean package                    # Build with tests
mvn clean package -DskipTests        # Build without tests
mvn clean install                    # Build and install to local repo

# === RUN ===
mvn spring-boot:run                  # Run service
mvn spring-boot:run -DskipTests      # Run without running tests first
java -jar target/*.jar               # Run built JAR

# === TEST ===
mvn test                             # Run all tests
mvn test -Dtest=TenantServiceTest    # Run specific test
mvn test -DskipTests=false           # Force run tests

# === DATABASE ===
mvn flyway:info                      # Check migration status
mvn flyway:migrate                   # Run migrations
mvn flyway:clean                     # Reset database

# === VERIFY ===
curl localhost:8085/api/v1/health    # Health check
curl localhost:8085/api/v1/info      # System info
```

---

## Support

For issues or questions:
1. Check this README
2. Review TESTING_GUIDE.md
3. Check Swagger UI for API details
4. Review logs: `tail -f logs/tabepm-service.log`

---

## License

Proprietary - SanRats Inc.