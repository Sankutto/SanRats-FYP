# SanRats Backend - Docker Architecture Diagram

## System Overview

```
┌─────────────────────────────────────────────────────────────────┐
│                        Docker Host                              │
│                                                                 │
│  ┏━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┓  │
│  ┃          Docker Compose - sanrats-network (bridge)       ┃  │
│  ┃                                                           ┃  │
│  ┃  ╔════════════════╗         ╔════════════════╗          ┃  │
│  ┃  ║   PostgreSQL   ║         ║     Redis      ║          ┃  │
│  ┃  ║   Database     ║         ║     Cache      ║          ┃  │
│  ┃  ║                ║         ║                ║          ┃  │
│  ┃  ║  Port: 5432    ║         ║  Port: 6379    ║          ┃  │
│  ┃  ║  Volume: PG    ║         ║  Volume: Redis ║          ┃  │
│  ┃  ╚═══════╤════════╝         ╚═══════╤════════╝          ┃  │
│  ┃          │                          │                    ┃  │
│  ┃          └──────────┬───────────────┘                    ┃  │
│  ┃                     │                                     ┃  │
│  ┃          ╔══════════╧═══════════╗                        ┃  │
│  ┃          ║   TABEPM Service     ║                        ┃  │
│  ┃          ║  Platform Manager    ║                        ┃  │
│  ┃          ║                      ║                        ┃  │
│  ┃          ║    Port: 8085        ║                        ┃  │
│  ┃          ║    Health: /actuator ║                        ┃  │
│  ┃          ╚══════════╤═══════════╝                        ┃  │
│  ┃                     │                                     ┃  │
│  ┃         ┌───────────┼───────────┐                        ┃  │
│  ┃         │           │           │                        ┃  │
│  ┃    ╔════╧════╗ ╔════╧════╗ ╔════╧════╗                  ┃  │
│  ┃    ║Employee ║ ║  Leave  ║ ║Attendance║                 ┃  │
│  ┃    ║ Service ║ ║ Service ║ ║ Service ║                 ┃  │
│  ┃    ║  :8081  ║ ║  :8082  ║ ║  :8083  ║                 ┃  │
│  ┃    ╚═════════╝ ╚═════════╝ ╚═════════╝                 ┃  │
│  ┃                                                           ┃  │
│  ┃    ╔═════════╗ ╔═══════════╗ ╔═══════════╗              ┃  │
│  ┃    ║ Payroll ║ ║ TechCorp  ║ ║HealthCare ║              ┃  │
│  ┃    ║ Service ║ ║  Custom   ║ ║  Custom   ║              ┃  │
│  ┃    ║  :8084  ║ ║   :8091   ║ ║   :8092   ║              ┃  │
│  ┃    ╚═════════╝ ╚═══════════╝ ╚═══════════╝              ┃  │
│  ┃                                                           ┃  │
│  ┃                 ╔═════════════════╗                      ┃  │
│  ┃                 ║ Manufacturing   ║                      ┃  │
│  ┃                 ║    Custom       ║                      ┃  │
│  ┃                 ║     :8093       ║                      ┃  │
│  ┃                 ╚═════════════════╝                      ┃  │
│  ┃                                                           ┃  │
│  ┗━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┛  │
│                                                                 │
│  Volumes:                                                       │
│  • postgres_data ─── Persistent database storage               │
│  • redis_data ────── Persistent cache storage                  │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
         │                    │                    │
         ▼                    ▼                    ▼
    localhost:5432      localhost:8085      localhost:8081-8093
```

## Service Dependencies

```
                        Start Order
                        
1. Infrastructure Layer:
   ┌─────────────┐
   │ PostgreSQL  │ ◄─── Must be healthy first
   └─────────────┘
   ┌─────────────┐
   │    Redis    │ ◄─── Must be healthy first
   └─────────────┘

2. Platform Layer:
   ┌─────────────┐
   │   TABEPM    │ ◄─── Depends on: PostgreSQL, Redis
   └─────────────┘

3. Service Layer:
   ┌─────────────┐
   │  Employee   │ ◄─── Depends on: PostgreSQL, Redis, TABEPM
   │   Leave     │
   │ Attendance  │
   │  Payroll    │
   └─────────────┘

4. Customization Layer:
   ┌─────────────┐
   │  TechCorp   │ ◄─── Depends on: PostgreSQL, Redis, TABEPM
   │ HealthCare  │
   │Manufacturing│
   └─────────────┘
```

## Network Communication

```
External Requests
      │
      ▼
┌─────────────┐
│  Host OS    │
│ localhost   │
└─────┬───────┘
      │
      ▼ Port Mapping (host:container)
      │ 8085:8085, 8081:8081, etc.
      │
┌─────▼────────────────────────────────────┐
│    sanrats-network (Docker Bridge)       │
│                                           │
│  Services communicate via service names: │
│                                           │
│  postgres:5432                            │
│  redis:6379                               │
│  tabepm-service:8085                      │
│  employee-service:8081                    │
│  leave-service:8082                       │
│  attendance-service:8083                  │
│  payroll-service:8084                     │
│  techcorp-customizations:8091             │
│  healthcare-customizations:8092           │
│  manufacturing-customizations:8093        │
│                                           │
└───────────────────────────────────────────┘
```

## Data Flow

```
Client Request
     │
     ▼
┌─────────────────┐
│  API Gateway    │  (Future - not yet implemented)
│  /Middleware    │
└────────┬────────┘
         │
         ▼
┌─────────────────┐
│  Core Services  │  (Employee, Leave, Attendance, Payroll)
│                 │
│  1. Validate    │
│  2. Resolve EP  │◄────────┐
│  3. Process     │         │
│  4. Cache       │         │
└────────┬────────┘         │
         │                  │
         ├────────────────┐ │
         │                │ │
         ▼                ▼ │
┌─────────────┐  ┌─────────────────┐
│ PostgreSQL  │  │  TABEPM Service │
│             │  │                 │
│ • Tenant 1  │  │ • EP Registry   │
│ • Tenant 2  │  │ • Config Mgmt   │
│ • Tenant 3  │  │ • Version Ctrl  │
│ • Platform  │  └─────────────────┘
└─────────────┘           │
         │                │
         ▼                ▼
┌─────────────┐  ┌─────────────────┐
│    Redis    │  │ Customizations  │
│             │  │                 │
│ • Sessions  │  │ • TechCorp      │
│ • Cache     │  │ • HealthCare    │
│ • EP Resol  │  │ • Manufacturing │
└─────────────┘  └─────────────────┘
```

## Build Process

```
┌──────────────────────────────────────────────────────────┐
│                    Dockerfile                            │
│                                                          │
│  Stage 1: Builder                                        │
│  ┌────────────────────────────────────────────┐         │
│  │  FROM maven:3.9-eclipse-temurin-23         │         │
│  │                                             │         │
│  │  1. Copy pom.xml files                      │         │
│  │  2. Download dependencies (cached)          │         │
│  │  3. Copy source code                        │         │
│  │  4. Build all modules                       │         │
│  │     mvn clean package -DskipTests           │         │
│  │                                             │         │
│  │  Result: .jar files in target/             │         │
│  └────────────────────────────────────────────┘         │
│                      │                                   │
│                      ▼                                   │
│  Stage 2-9: Runtime (per service)                       │
│  ┌────────────────────────────────────────────┐         │
│  │  FROM eclipse-temurin:23-jre               │         │
│  │                                             │         │
│  │  1. Copy .jar from builder                 │         │
│  │  2. Expose port                            │         │
│  │  3. Set entrypoint: java -jar app.jar      │         │
│  │                                             │         │
│  │  Result: Lightweight runtime image         │         │
│  └────────────────────────────────────────────┘         │
│                                                          │
└──────────────────────────────────────────────────────────┘
```

## Volume Mounts

```
Docker Host                     Container
─────────────                   ─────────────

Named Volumes (managed by Docker):
  postgres_data   ──────────►   /var/lib/postgresql/data
  redis_data      ──────────►   /data

Bind Mounts (init scripts):
  ./docker/init-scripts ───────►  /docker-entrypoint-initdb.d
```

## Health Check Flow

```
Docker Compose Startup
         │
         ▼
┌─────────────────┐
│  PostgreSQL     │
│  Starting...    │
└────────┬────────┘
         │
         ▼
┌─────────────────┐
│  Health Check   │  pg_isready -U postgres
│  Every 10s      │  (retries: 5, timeout: 5s)
└────────┬────────┘
         │
         ▼
┌─────────────────┐
│  Status: Healthy│  ✓
└────────┬────────┘
         │
         ▼
┌─────────────────┐
│  Dependent      │  TABEPM, Services can now start
│  Services Start │
└─────────────────┘
```

## Resource Allocation

```
Service              Memory   CPU    Storage
─────────────────────────────────────────────
PostgreSQL           512MB    0.5    10GB
Redis                256MB    0.25   1GB
TABEPM Service       512MB    0.5    -
Employee Service     512MB    0.5    -
Leave Service        512MB    0.5    -
Attendance Service   512MB    0.5    -
Payroll Service      512MB    0.5    -
TechCorp Custom      512MB    0.5    -
HealthCare Custom    512MB    0.5    -
Manufacturing Custom 512MB    0.5    -
─────────────────────────────────────────────
TOTAL                ~5GB     4.5    11GB

Recommended Docker allocation: 8GB RAM, 6 CPU cores
```

## Security Architecture

```
External Access (Host Ports)
         │
         │ Only mapped ports accessible
         │
         ▼
┌────────────────────────────────────┐
│   Docker Bridge Network            │
│   (Internal Communication)         │
│                                    │
│   Services use:                    │
│   • Service names (DNS)            │
│   • Internal ports                 │
│   • Isolated from host network     │
│                                    │
│   No direct external access        │
│   (except mapped ports)            │
└────────────────────────────────────┘
```

## Deployment Modes

### Mode 1: Full Stack
```bash
docker-compose up -d
```
- All services in containers
- Complete isolation
- Production-like environment

### Mode 2: Development
```bash
docker-compose -f docker-compose.dev.yml up -d
```
- Only PostgreSQL + Redis in containers
- Services run from IDE
- Faster iteration

### Mode 3: Selective
```bash
docker-compose up -d postgres redis tabepm-service employee-service
```
- Mix of containerized and local
- Test specific interactions
- Resource optimization

---

**Legend:**
- ╔═══╗ Infrastructure/Database
- ┌───┐ Application Service
- ──►   Data flow
- ◄──   Dependency
- │     Connection
