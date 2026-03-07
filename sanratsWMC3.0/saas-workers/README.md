# SaaS Onboarding External Workers

Node.js external workers for Flowable subscription onboarding workflow.

## Quick Start

```bash
# Install dependencies
npm install

# Configure
cp .env.example .env
# Edit .env with your settings

# Run
npm start
```

## Workers Implemented

| Worker Topic               | Purpose                        | Idempotent |
| -------------------------- | ------------------------------ | ---------- |
| `validate-signup-data`     | Validate tenant & plan         | ✅         |
| `create-tenant`            | Create tenant record           | ✅         |
| `create-admin-user`        | Create admin user with bcrypt  | ✅         |
| `process-payment`          | Stripe payment processing      | ✅         |
| `fraud-check`              | Risk scoring                   | ✅         |
| `provision-resources`      | Setup resources                | ✅         |
| `store-audit`              | Save audit trail               | ✅         |
| `compensate-tenant`        | Cancel tenant (payment failed) | ✅         |
| `rollback-fraud-rejection` | Refund (fraud rejected)        | ✅         |
| `compensate-provisioning`  | Cleanup (provisioning failed)  | ✅         |

## Requirements

- Node.js 18+
- PostgreSQL (running via Docker)
- Flowable engine (running via Docker)
- Stripe account (for payment processing)

## Environment Variables

```
FLOWABLE_BASE_URL=http://localhost:8080/flowable-task
DB_HOST=localhost
DB_PORT=5432
DB_NAME=flowable
STRIPE_SECRET_KEY=sk_test_...
```

## Architecture

```
Flowable Engine
    ↓ (creates external tasks)
External Task Queue
    ↓ (polling)
Workers (this app)
    ↓ (executes business logic)
    ├→ Database
    ├→ Stripe API
    └→ Complete/Fail Task
```

## Scaling

Run multiple worker instances:

```bash
# Terminal 1
node index.js

# Terminal 2
node index.js

# Terminal 3
node index.js
```

Flowable automatically distributes work across all workers!

## Monitoring

Health check:

```bash
curl http://localhost:3003/health
```

View logs:

```bash
tail -f workers.log
```

## Testing

See [SAAS-TESTING-GUIDE.md](../SAAS-TESTING-GUIDE.md) for complete testing scenarios.

## Production

Build Docker image:

```bash
docker build -t saas-workers .
docker run -d --env-file .env saas-workers
```

Scale with Kubernetes:

```bash
kubectl scale deployment saas-workers --replicas=5
```

## Documentation

- [Full Architecture](../SAAS-ONBOARDING-WORKFLOW.md)
- [Implementation Guide](../SAAS-WORKERS-GUIDE.md)
- [Testing Guide](../SAAS-TESTING-GUIDE.md)
