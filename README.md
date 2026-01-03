# SanRats - Multi-Tenant HR Management System

A comprehensive SaaS-based Human Resource Management System with dynamic extension points, multi-tenancy, and industry-specific customizations.

## 🏗️ System Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                    SanRats Platform                         │
├─────────────────────────────────────────────────────────────┤
│                                                             │
│  ┌──────────────┐         ┌──────────────┐                │
│  │  Admin UI    │         │  Frontend    │                │
│  │  (React)     │         │  (React)     │                │
│  │  Port: 3001  │         │  Port: 3000  │                │
│  └──────┬───────┘         └──────┬───────┘                │
│         │                        │                         │
│         └────────────┬───────────┘                         │
│                      │                                      │
│              ┌───────▼────────┐                            │
│              │  Middleware    │                            │
│              │  API Gateway   │                            │
│              │  (Go)          │                            │
│              │  Port: 8080    │                            │
│              └───────┬────────┘                            │
│                      │                                      │
│         ┌────────────┼────────────┐                        │
│         │                         │                        │
│  ┌──────▼──────┐         ┌───────▼──────┐                │
│  │   TABEPM    │         │ Core Services│                 │
│  │  Platform   │         │  - Employee  │                 │
│  │  :8085      │         │  - Leave     │                 │
│  └─────────────┘         │  - Attendance│                 │
│                          │  - Payroll   │                 │
│                          │  :8081-8084  │                 │
│                          └──────────────┘                 │
│                                 │                          │
│                   ┌─────────────┴─────────────┐           │
│                   │                           │           │
│            ┌──────▼──────┐           ┌───────▼──────┐    │
│            │ PostgreSQL  │           │    Redis     │    │
│            │   :5432     │           │    :6379     │    │
│            └─────────────┘           └──────────────┘    │
│                                                           │
│  ┌────────────────────────────────────────────────────┐  │
│  │        Tenant-Specific Customizations              │  │
│  │  • TechCorp (8091)                                 │  │
│  │  • HealthCare (8092)                               │  │
│  │  • Manufacturing (8093)                            │  │
│  └────────────────────────────────────────────────────┘  │
│                                                           │
└─────────────────────────────────────────────────────────────┘
```

## 📦 Project Structure

```
SanRats-FYP/
├── middleware/              # Go-based API Gateway & Policy Engine
│   ├── cmd/server/         # Server entry point
│   ├── internal/           # Internal packages
│   │   ├── gateway/        # Gateway implementation
│   │   ├── policy/         # OPA policy management
│   │   └── auth/           # Authentication
│   └── Dockerfile
│
├── sanratsbe/              # Spring Boot Backend Services
│   ├── common/             # Shared utilities
│   ├── extension-point-sdk/# Extension framework
│   ├── tabepm-service/     # Platform configuration
│   ├── employee-service/   # Employee management
│   ├── leave-service/      # Leave management
│   ├── attendance-service/ # Attendance tracking
│   ├── payroll-service/    # Payroll processing
│   ├── techcorp-customizations/
│   ├── healthcare-customizations/
│   ├── manufacturing-customizations/
│   └── Dockerfile
│
├── sanrats-admin/          # Admin UI (React + Vite)
│   ├── src/
│   └── Dockerfile
│
├── sanratsFE/              # Main Frontend (React)
│   └── packages/
│
├── docker-compose.yml      # Full system orchestration
├── docker-compose.dev.yml  # Development infrastructure
├── docker-start.bat        # Windows start script
└── docker-start.sh         # Linux/Mac start script
```

## 🚀 Quick Start

### Prerequisites

- Docker 20.10+
- Docker Compose 2.0+
- 8GB+ RAM for Docker
- 20GB free disk space

### Option 1: Full System (Recommended for first run)

```bash
# Windows
docker-start.bat full

# Linux/Mac
chmod +x docker-start.sh
./docker-start.sh full

# Or directly
docker-compose up -d
```

This starts everything:
- Infrastructure (PostgreSQL, Redis)
- All backend services (8 microservices)
- Middleware (API Gateway)
- Admin UI

**Wait 60 seconds** for all services to start, then access:

- **Admin UI**: http://localhost:3001
- **API Gateway**: http://localhost:8080
- **Swagger UI**: http://localhost:8085/swagger-ui.html

### Option 2: Development Mode

For active development with IDE:

```bash
# Start only infrastructure
docker-compose -f docker-compose.dev.yml up -d

# Run services from your IDE
# They will connect to localhost:5432 (PostgreSQL) and localhost:6379 (Redis)
```

### Option 3: Selective Start

```bash
# Backend only
docker-start.bat backend

# Frontend + Middleware only
docker-start.bat frontend

# Or custom selection
docker-compose up -d postgres redis tabepm-service employee-service middleware admin-ui
```

## 🎯 Service Endpoints

| Service | Port | URL | Purpose |
|---------|------|-----|---------|
| Admin UI | 3001 | http://localhost:5927 | Admin interface |
| Middleware | 8080 | http://localhost:8080 | API Gateway |
| TABEPM | 8085 | http://localhost:8085 | Platform config |
| Employee | 8081 | http://localhost:8081 | Employee mgmt |
| Leave | 8082 | http://localhost:8082 | Leave mgmt |
| Attendance | 8083 | http://localhost:8083 | Attendance |
| Payroll | 8084 | http://localhost:8084 | Payroll |
| TechCorp | 8091 | http://localhost:8091 | Customizations |
| HealthCare | 8092 | http://localhost:8092 | Customizations |
| Manufacturing | 8093 | http://localhost:8093 | Customizations |
| PostgreSQL | 5432 | localhost:5432 | Database |
| Redis | 6379 | localhost:6379 | Cache |

## 🔧 Common Commands

```bash
# Check status
docker-compose ps

# View logs (all services)
docker-compose logs -f

# View specific service logs
docker-compose logs -f middleware

# Restart a service
docker-compose restart employee-service

# Stop everything
docker-compose down

# Stop and remove data (clean slate)
docker-compose down -v

# Rebuild a service
docker-compose build middleware

# Rebuild everything
docker-compose build --no-cache
```

## 📚 Documentation

Each component has detailed documentation:

### Backend (Spring Boot)
- [sanratsbe/README.md](sanratsbe/README.md) - Main backend docs
- [sanratsbe/DOCKER_START_HERE.md](sanratsbe/DOCKER_START_HERE.md) - Docker guide
- [sanratsbe/QUICKSTART.md](sanratsbe/QUICKSTART.md) - Quick start

### Middleware (Go)
- [middleware/README.md](middleware/README.md) - Middleware docs
- [middleware/GATEWAY.md](middleware/GATEWAY.md) - Gateway implementation
- [middleware/OPA_INTEGRATION_SUMMARY.md](middleware/OPA_INTEGRATION_SUMMARY.md) - Policy engine

### Admin UI (React)
- [sanrats-admin/README.md](sanrats-admin/README.md) - Admin UI docs

### Frontend (React)
- [sanratsFE/README.md](sanratsFE/README.md) - Frontend docs

### Complete System
- [COMPLETE_USER_FLOW_GUIDE.md](COMPLETE_USER_FLOW_GUIDE.md) - User flows

## 🏗️ Technology Stack

### Backend
- **Language**: Java 23
- **Framework**: Spring Boot 3.3.5
- **Database**: PostgreSQL 16
- **Cache**: Redis 7
- **Build**: Maven 3.9
- **Migration**: Flyway
- **API Docs**: SpringDoc OpenAPI

### Middleware
- **Language**: Go 1.21+
- **Router**: Gorilla Mux
- **Policy Engine**: Open Policy Agent (OPA)
- **Database**: PostgreSQL, Redis

### Frontend
- **Framework**: React 18
- **Build**: Vite 5
- **Language**: TypeScript
- **UI**: TailwindCSS, Ant Design

## 🔐 Multi-Tenancy

The system uses **schema-based multi-tenancy**:

- **Tenant Identification**: Via `X-Tenant-ID` header
- **Schema Routing**: Dynamic datasource routing
- **Data Isolation**: Complete separation per tenant
- **Extension Points**: Tenant-specific customizations

### Default Tenants

1. **tenant_001** - TechCorp (Tech industry)
2. **tenant_002** - HealthCare Inc (Healthcare)
3. **tenant_003** - ManufacturingCo (Manufacturing)

## 🔌 Extension Point System

The platform supports runtime customizations:

1. **Define Extension Points** in core services
2. **Register Implementations** via TABEPM
3. **Runtime Resolution** with dynamic loading
4. **Version Management** for multiple versions

Example extension points:
- Employee validation rules
- Leave approval workflows
- Attendance calculations
- Payroll formulas

## 🐛 Troubleshooting

### Services won't start?

```bash
# Check logs
docker-compose logs -f service-name

# Check health
docker-compose ps

# Rebuild without cache
docker-compose build --no-cache service-name
```

### Port conflicts?

Edit `docker-compose.yml` and change host port:
```yaml
ports:
  - "9081:8081"  # Use 9081 instead of 8081
```

### Database connection issues?

```bash
# Check PostgreSQL is running
docker-compose ps postgres

# Connect to database
docker exec -it sanrats-postgres psql -U postgres -d sanratsdb
```

### Out of memory?

Increase Docker memory:
1. Open Docker Desktop
2. Settings → Resources → Memory
3. Set to 8GB or higher
4. Apply & Restart

### Clean rebuild?

```bash
docker-compose down -v
docker system prune -a -f
docker-compose up --build -d
```

## 🧪 Testing

### Integration Tests

```bash
# Backend
cd sanratsbe
mvn test

# Middleware
cd middleware
go test ./...
```

### API Testing

Use the provided Postman collection:
- [middleware/SAN-RATS-Middleware.postman_collection.json](middleware/SAN-RATS-Middleware.postman_collection.json)

## 📊 Monitoring

### Health Checks

All services expose health endpoints:
```bash
curl http://localhost:8085/actuator/health  # TABEPM
curl http://localhost:8081/actuator/health  # Employee
curl http://localhost:8080/health           # Middleware
```

### Logs

```bash
# All services
docker-compose logs -f

# Specific service
docker-compose logs -f middleware

# Follow last 100 lines
docker-compose logs --tail=100 -f
```

### Metrics

Spring Boot services expose metrics via Actuator:
- http://localhost:8085/actuator/metrics
- http://localhost:8081/actuator/metrics

## 🚀 Deployment

### Development
```bash
docker-compose -f docker-compose.dev.yml up -d
```

### Production

For production deployment:

1. Use orchestration (Kubernetes, ECS, etc.)
2. Set up secrets management
3. Configure SSL/TLS
4. Enable monitoring (Prometheus/Grafana)
5. Set up centralized logging
6. Use managed database services
7. Implement auto-scaling
8. Configure load balancing
9. Enable automated backups

## 🤝 Contributing

1. Create feature branch
2. Make changes
3. Write tests
4. Update documentation
5. Submit pull request

## 📄 License

Proprietary - SanRats Project

## 👥 Team

SLIIT 4th Year Research Project

## 📞 Support

For issues:
1. Check documentation
2. Review logs: `docker-compose logs -f`
3. Check status: `docker-compose ps`
4. Contact development team

---

**🎉 Quick Start**: `docker-compose up -d` and access http://localhost:3001

**📚 Full Docs**: See component-specific README files

**🐳 Docker Help**: Run `docker-start.bat` or `docker-start.sh` for interactive menu
