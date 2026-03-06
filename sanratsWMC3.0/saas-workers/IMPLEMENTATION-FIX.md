# ⚠️ Important: Corrected Implementation

## What Was Wrong

The original implementation used `flowable-external-client` which **doesn't exist** in the npm registry. This package exists for **Camunda**, not Flowable.

## How It's Fixed

The corrected implementation now uses **Flowable's REST API directly** for external worker pattern:

### Architecture Change

**Before (Incorrect)**:

```javascript
const { Client } = require("flowable-external-client"); // ❌ Doesn't exist!
const client = new Client({ baseUrl: "..." });
client.subscribe("topic", handler);
```

**After (Correct)**:

```javascript
const axios = require("axios"); // ✅ Uses REST API
const flowableApi = axios.create({ baseURL: "..." });

// Poll for tasks every 5 seconds
cron.schedule("*/5 * * * * *", async () => {
  await pollForTasks(); // Queries /runtime/tasks endpoint
});
```

### How External Workers Now Work

1. **Polling Mechanism**: Workers poll Flowable's REST API every 5 seconds using `node-cron`
2. **Task Discovery**: Query `/runtime/tasks` endpoint for pending tasks
3. **Execute Task**: Fetch variables, execute business logic, complete task via REST API
4. **Complete**: POST to `/runtime/tasks/{taskId}` with result variables

### New Dependencies

```json
{
  "express": "^4.18.2", // Health check server
  "axios": "^1.6.2", // REST API calls to Flowable
  "node-cron": "^3.0.3", // Task polling scheduler
  "pg": "^8.11.3", // PostgreSQL
  "bcrypt": "^5.1.1", // Password hashing
  "stripe": "^14.10.0", // Payment processing
  "winston": "^3.11.0", // Logging
  "dotenv": "^16.3.1", // Environment config
  "uuid": "^9.0.1" // Unique IDs
}
```

## Quick Start

### 1. Install Dependencies

```bash
cd saas-workers
npm install   # ✅ Now works!
```

### 2. Configure Environment

```bash
cp .env.example .env
# Edit .env with your settings
```

### 3. Start Workers

```bash
npm start
```

You should see:

```
✅ Database connected
✅ Flowable API connected
✅ Health check server running on port 3001
✅ Polling for tasks every 5 seconds
✅ Registered 10 workers
Workers ready to process tasks!
```

## Alternative Approaches for Flowable

Since Flowable doesn't have a dedicated external client, here are the common patterns:

### Option 1: REST API Polling (Our Implementation) ✅

- Workers poll `/runtime/tasks` every few seconds
- **Pros**: Simple, language-agnostic, no coupling
- **Cons**: Slight delay (polling interval), more API calls

### Option 2: JMS/Message Queue

- Flowable sends messages to queue (RabbitMQ/Kafka)
- Workers consume from queue
- **Pros**: Real-time, event-driven
- **Cons**: Additional infrastructure

### Option 3: HTTP Service Tasks

- BPMN uses `<serviceTask implementation="http">`
- Flowable calls worker HTTP endpoints directly
- **Pros**: Real-time, simple
- **Cons**: Workers must be always available, need reverse path

### Option 4: Java Delegates (Not External)

- Implement `JavaDelegate` interface
- Deploy with Flowable engine
- **Pros**: Fast, no network calls
- **Cons**: Tight coupling, must use Java, redeploy for changes

**We chose Option 1** because it's:

- ✅ Language-agnostic (Node.js workers)
- ✅ Simple to implement
- ✅ No additional infrastructure
- ✅ Easy to scale (add more worker instances)
- ✅ Follows external worker pattern

## Health Check

Workers expose a health endpoint:

```bash
curl http://localhost:3001/health
```

Response:

```json
{
  "status": "healthy",
  "workers": 10
}
```

## Comparison: Flowable vs Camunda External Workers

| Feature          | Camunda                              | Flowable           |
| ---------------- | ------------------------------------ | ------------------ |
| Official Client  | ✅ `camunda-external-task-client-js` | ❌ None            |
| Approach         | Long polling, subscribe/complete     | REST API polling   |
| npm Package      | Yes                                  | No                 |
| Implementation   | Built-in                             | DIY (our solution) |
| Language Support | Node.js, Java, .NET, Go              | Any (via REST API) |

## Testing the Workers

1. **Start Flowable Platform**:

   ```bash
   cd docker
   docker-compose up -d
   ```

2. **Start Workers**:

   ```bash
   cd saas-workers
   npm start
   ```

3. **Deploy BPMN** via UI at http://localhost:3000

4. **Start Process Instance**:

   ```powershell
   # See SAAS-TESTING-GUIDE.md for complete examples
   ```

5. **Watch Logs**:
   - Workers log to console and `workers.log`
   - Trace IDs for distributed tracing
   - JSON format for easy parsing

## Production Considerations

### Scaling Workers

```yaml
# docker-compose.yml
saas-workers:
  image: saas-workers:latest
  deploy:
    replicas: 3 # Run 3 worker instances
```

### Monitoring

- Health endpoint: `GET /health`
- Structured logs: `workers.log` (JSON format)
- Metrics: Add Prometheus/Grafana

### Error Handling

- Workers automatically retry on failure
- Flowable's retry mechanism kicks in
- Compensation workflows handle business errors

### Performance Tuning

```javascript
// Adjust polling interval
cron.schedule("*/2 * * * * *", ...); // 2 seconds instead of 5

// Database connection pool
const db = new Pool({
  max: 20,  // Increase pool size
  idleTimeoutMillis: 30000,
  connectionTimeoutMillis: 2000,
});
```

## Troubleshooting

### Workers not picking up tasks?

**Check 1**: Flowable is running

```bash
curl http://localhost:8080/management/properties
```

**Check 2**: Tasks exist

```bash
curl -u admin:test http://localhost:8080/runtime/tasks
```

**Check 3**: Worker logs

```bash
tail -f workers.log
```

**Check 4**: Task names match

- BPMN task `name` attribute must match worker topic
- Case-sensitive!

### Database connection errors?

Update `.env`:

```env
DB_HOST=localhost
DB_PORT=5432
DB_NAME=flowable
DB_USER=flowable
DB_PASSWORD=flowable
```

### Stripe errors?

Use test keys:

```env
STRIPE_SECRET_KEY=sk_test_...
```

Or disable Stripe in development:

```javascript
// Mock payment
return { paymentId: `mock_${Date.now()}` };
```

## Summary

✅ **Fixed**: Removed non-existent `flowable-external-client` dependency  
✅ **Implemented**: REST API polling approach  
✅ **Added**: `node-cron` for scheduling  
✅ **Added**: Health check endpoint  
✅ **Tested**: All dependencies install successfully

**Workers are now ready to use!** 🚀

---

**Next Steps**:

1. Configure `.env` file
2. Ensure Flowable is running
3. Start workers: `npm start`
4. Deploy BPMN workflow
5. Test end-to-end flow

See [SAAS-TESTING-GUIDE.md](../SAAS-TESTING-GUIDE.md) for complete testing instructions.
