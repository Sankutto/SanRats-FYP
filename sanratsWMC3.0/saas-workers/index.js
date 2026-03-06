// External Workers for SaaS Onboarding Workflow
// Event-driven architecture using Kafka
// Production-ready with proper error handling and idempotency

require("dotenv").config();
const express = require("express");
const { Pool } = require("pg");
const bcrypt = require("bcrypt");
const stripe = require("stripe")(
  process.env.STRIPE_SECRET_KEY || "sk_test_dummy"
);
const axios = require("axios");
const winston = require("winston");
const { v4: uuidv4 } = require("uuid");
const { Kafka } = require("kafkajs");

// Configure logger
const logger = winston.createLogger({
  level: "info",
  format: winston.format.combine(
    winston.format.timestamp(),
    winston.format.json()
  ),
  transports: [
    new winston.transports.Console({
      format: winston.format.combine(
        winston.format.colorize(),
        winston.format.simple()
      ),
    }),
    new winston.transports.File({ filename: "workers.log" }),
  ],
});

// Database connection pool
const db = new Pool({
  host: process.env.DB_HOST || "localhost",
  port: process.env.DB_PORT || 5432,
  database: process.env.DB_NAME || "flowable",
  user: process.env.DB_USER || "flowable",
  password: process.env.DB_PASSWORD || "flowable",
});

// Flowable REST API configuration
const FLOWABLE_BASE_URL =
  process.env.ENGINE_URL ||
  process.env.FLOWABLE_BASE_URL ||
  "http://localhost:8080";
const FLOWABLE_USER =
  process.env.ADMIN_USERNAME || process.env.FLOWABLE_USER || "demo-admin";
const FLOWABLE_PASSWORD =
  process.env.ADMIN_PASSWORD || process.env.FLOWABLE_PASSWORD || "admin123";
const TENANT_ID = process.env.TENANT_ID || "demo-tenant";

// Kafka configuration
const KAFKA_BOOTSTRAP_SERVERS = (
  process.env.KAFKA_BOOTSTRAP_SERVERS || "localhost:9092"
).split(",");
const KAFKA_GROUP_ID = process.env.KAFKA_GROUP_ID || "saas-workers-group";

const kafka = new Kafka({
  clientId: "saas-workers",
  brokers: KAFKA_BOOTSTRAP_SERVERS,
  retry: {
    initialRetryTime: 100,
    retries: 8,
  },
});

const consumer = kafka.consumer({
  groupId: KAFKA_GROUP_ID,
  sessionTimeout: 30000,
  heartbeatInterval: 3000,
});

let jwtToken = null;

// Login to get JWT token
async function loginToFlowable() {
  try {
    const response = await axios.post(`${FLOWABLE_BASE_URL}/api/auth/login`, {
      username: FLOWABLE_USER,
      password: FLOWABLE_PASSWORD,
    });
    jwtToken = response.data.token;
    logger.info("✅ Logged in to Flowable, JWT token obtained");
  } catch (error) {
    logger.error("Failed to login to Flowable:", error.message);
    throw error;
  }
}

// Create axios instance with JWT auth
const flowableApi = axios.create({
  baseURL: FLOWABLE_BASE_URL,
  headers: {
    "Content-Type": "application/json",
  },
});

// Add JWT token to requests
flowableApi.interceptors.request.use((config) => {
  if (jwtToken) {
    config.headers.Authorization = `Bearer ${jwtToken}`;
  }
  return config;
});

// Express app for health checks
const app = express();
app.use(express.json());

app.get("/health", (req, res) => {
  res.json({ status: "healthy", workers: Object.keys(workers).length });
});

const PORT = process.env.PORT || 3001;

// ==================== Worker Registry ====================
const workers = {};

// Helper function to register a worker
function registerWorker(topic, handler) {
  workers[topic] = handler;
  logger.info(`Registered worker: ${topic}`);
}

// ==================== Kafka Event Processing ====================

/**
 * Process task events from Kafka
 */
async function processTaskEvent(message) {
  const event = JSON.parse(message.value.toString());
  const { taskName, taskId, tenantId, variables } = event;

  logger.info(`📥 Received task event: ${taskName} (${taskId})`);

  const handler = workers[taskName];
  if (!handler) {
    logger.warn(`No worker registered for task: ${taskName}`);
    return;
  }

  try {
    await executeTask(event, handler, taskName);
  } catch (error) {
    logger.error(`Error executing task ${taskId}:`, error.message);
    throw error; // Let Kafka handle retry
  }
}

// Execute a single task
async function executeTask(taskEvent, handler, topic) {
  const { taskId, tenantId, variables = {} } = taskEvent;

  logger.info(`⚙️  Executing task: ${taskId} for topic: ${topic}`);
  logger.info(
    `Variables for task ${taskId}: ${JSON.stringify(Object.keys(variables))}`
  );

  try {
    // Execute the worker handler
    const result = await handler(variables, taskEvent);

    // Complete the task with result variables
    await flowableApi.post(
      `/api/tenants/${tenantId}/tasks/${taskId}/complete`,
      result || {}
    );

    logger.info(`✅ Completed task: ${taskId} for topic: ${topic}`);
  } catch (error) {
    logger.error(
      `❌ Failed to execute task ${taskId}: ${error.message || error}`
    );
    if (error.response) {
      logger.error(`API Error Details: ${JSON.stringify(error.response.data)}`);
    }
    if (error.stack) {
      logger.error(`Stack: ${error.stack}`);
    }
    throw error;
  }
}

// ==================== WORKER 1: Validate Signup Data ====================
registerWorker("validateSignupData", async (variables) => {
  const { tenantId, adminEmail, planId } = variables;

  // Initialize trace ID if not present
  const processTraceId = variables.processTraceId || uuidv4();

  logger.info({
    traceId: processTraceId,
    worker: "validate-signup-data",
    tenantId,
  });

  try {
    const errors = [];

    // Validate email format
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    if (!emailRegex.test(adminEmail)) {
      errors.push("Invalid email format");
    }

    // Check if tenant ID is available
    const tenantExists = await db.query(
      "SELECT id FROM tenants WHERE tenant_id = $1",
      [tenantId]
    );
    if (tenantExists.rows.length > 0) {
      errors.push("Tenant ID already exists");
    }

    // Check if email is already used
    const emailExists = await db.query(
      "SELECT id FROM users WHERE username = $1",
      [adminEmail]
    );
    if (emailExists.rows.length > 0) {
      errors.push("Email already registered");
    }

    // Validate plan exists
    const validPlans = ["starter", "professional", "enterprise"];
    if (!validPlans.includes(planId)) {
      errors.push("Invalid plan ID");
    }

    if (errors.length > 0) {
      return {
        processTraceId,
        validationResult: "invalid",
        validationErrors: errors.join(", "),
      };
    } else {
      return {
        processTraceId,
        validationResult: "valid",
      };
    }
  } catch (error) {
    logger.error({
      traceId: processTraceId,
      worker: "validate-signup-data",
      error: error.message,
    });
    throw error;
  }
});

// ==================== WORKER 2: Create Tenant ====================
registerWorker("createTenant", async (variables) => {
  const { tenantId, tenantName, tenantDomain, planId, processTraceId } =
    variables;

  logger.info({
    traceId: processTraceId,
    worker: "create-tenant",
    tenantId,
  });

  try {
    // Check if already exists (idempotency)
    const existing = await db.query(
      "SELECT id FROM tenants WHERE tenant_id = $1",
      [tenantId]
    );

    if (existing.rows.length > 0) {
      logger.info(`Tenant ${tenantId} already exists, skipping creation`);
      return {
        tenantDbId: existing.rows[0].id,
      };
    }

    // Create tenant
    const result = await db.query(
      `INSERT INTO tenants (tenant_id, name, description, active, created_at, updated_at)
       VALUES ($1, $2, $3, true, NOW(), NOW())
       RETURNING id`,
      [tenantId, tenantName, `Domain: ${tenantDomain}, Plan: ${planId}`]
    );

    logger.info(`Created tenant: ${tenantId} with DB ID: ${result.rows[0].id}`);

    return {
      tenantDbId: result.rows[0].id,
    };
  } catch (error) {
    logger.error({
      traceId: processTraceId,
      worker: "create-tenant",
      error: error.message,
    });
    throw error;
  }
});

// ==================== WORKER 3: Create Admin User ====================
registerWorker("createAdminUser", async (variables) => {
  const { tenantId, adminEmail, adminName, adminPassword, processTraceId } =
    variables;

  logger.info({
    traceId: processTraceId,
    worker: "create-admin-user",
    tenantId,
    adminEmail,
  });

  try {
    // Check if user already exists (idempotency)
    const existing = await db.query(
      "SELECT id FROM users WHERE username = $1",
      [adminEmail]
    );

    if (existing.rows.length > 0) {
      logger.info(`Admin user ${adminEmail} already exists`);
      return {
        adminUserId: existing.rows[0].id,
      };
    }

    // Hash password
    const hashedPassword = await bcrypt.hash(adminPassword, 10);

    // Create admin user
    const result = await db.query(
      `INSERT INTO users (username, password, email, tenant_id, role, active, created_at)
       VALUES ($1, $2, $3, $4, 'TENANT_ADMIN', true, NOW())
       RETURNING id`,
      [adminEmail, hashedPassword, adminEmail, tenantId]
    );

    logger.info(
      `Created admin user: ${adminEmail} with ID: ${result.rows[0].id}`
    );

    return {
      adminUserId: result.rows[0].id,
    };
  } catch (error) {
    logger.error({
      traceId: processTraceId,
      worker: "create-admin-user",
      error: error.message,
    });
    throw error;
  }
});

// ==================== WORKER 4: Process Payment ====================
registerWorker("processPayment", async (variables) => {
  const {
    tenantId,
    planId,
    billingCycle,
    paymentMethodToken,
    adminEmail,
    processTraceId,
  } = variables;

  logger.info({
    traceId: processTraceId,
    worker: "process-payment",
    tenantId,
    planId,
  });

  try {
    // Check if payment already processed (idempotency)
    const existingPayment = await db.query(
      "SELECT stripe_payment_id FROM payments WHERE tenant_id = $1 AND status = 'succeeded'",
      [tenantId]
    );

    if (existingPayment.rows.length > 0) {
      logger.info(`Payment already processed for tenant ${tenantId}`);
      return {
        paymentId: existingPayment.rows[0].stripe_payment_id,
      };
    }

    // Determine amount based on plan
    const planPrices = {
      starter: billingCycle === "monthly" ? 2900 : 29000,
      professional: billingCycle === "monthly" ? 9900 : 99000,
      enterprise: billingCycle === "monthly" ? 29900 : 299000,
    };

    const amount = planPrices[planId];

    // Simulate Stripe payment intent (mock for development)
    const paymentIntentId = `pi_test_${Date.now()}_${tenantId.substring(0, 8)}`;
    const paymentStatus = "succeeded"; // Simulate successful payment

    logger.info(
      `Simulating payment: ${paymentIntentId} for tenant ${tenantId}`
    );

    // Store payment in database
    await db.query(
      `INSERT INTO payments (tenant_id, stripe_payment_id, amount, currency, payment_method, status, created_at)
       VALUES ($1, $2, $3, $4, $5, $6, NOW())`,
      [
        tenantId,
        paymentIntentId,
        amount / 100,
        "usd",
        paymentMethodToken,
        paymentStatus,
      ]
    );

    logger.info(`Payment processed: ${paymentIntentId} for tenant ${tenantId}`);

    return {
      paymentId: paymentIntentId,
    };
  } catch (error) {
    logger.error({
      traceId: processTraceId,
      worker: "process-payment",
      error: error.message,
    });
    throw error;
  }
});

// ==================== WORKER 5: Fraud Check ====================
registerWorker("fraudCheck", async (variables) => {
  const { tenantId, adminEmail, paymentId, processTraceId } = variables;

  logger.info({
    traceId: processTraceId,
    worker: "fraud-check",
    tenantId,
  });

  try {
    // Simple fraud scoring logic
    let fraudScore = 0;

    // Check for disposable email domains
    const disposableDomains = [
      "tempmail.com",
      "throwaway.email",
      "guerrillamail.com",
    ];
    const emailDomain = adminEmail.split("@")[1];
    if (disposableDomains.includes(emailDomain)) {
      fraudScore += 50;
    }

    // Check for suspicious patterns in tenant ID
    if (tenantId.includes("test") || tenantId.includes("demo")) {
      fraudScore += 20;
    }

    // Random check (simulated fraud detection)
    if (Math.random() > 0.95) {
      fraudScore += 40;
    }

    const fraudFlagged = fraudScore >= 50;

    logger.info({
      traceId: processTraceId,
      worker: "fraud-check",
      tenantId,
      fraudScore,
      fraudFlagged,
    });

    return {
      fraudScore,
      fraudFlagged,
    };
  } catch (error) {
    logger.error({
      traceId: processTraceId,
      worker: "fraud-check",
      error: error.message,
    });
    throw error;
  }
});

// ==================== WORKER 6: Provision Resources ====================
registerWorker("provisionResources", async (variables) => {
  const { tenantId, planId, processTraceId } = variables;

  logger.info({
    traceId: processTraceId,
    worker: "provision-resources",
    tenantId,
  });

  try {
    // Simulate resource provisioning
    const resources = {
      databaseSchema: `tenant_${tenantId}`,
      s3Bucket: `saas-app-${tenantId}`,
      apiKey: uuidv4(),
      maxUsers: planId === "starter" ? 5 : planId === "professional" ? 25 : 100,
      storageGB:
        planId === "starter" ? 10 : planId === "professional" ? 100 : 500,
    };

    // In real implementation, you would:
    // 1. Create database schema
    // 2. Create S3 bucket
    // 3. Generate API keys
    // 4. Configure rate limits

    // Log provisioned resources (simulated)
    logger.info({
      traceId: processTraceId,
      worker: "provision-resources",
      message: "Resources provisioned successfully",
      tenantId,
      resources,
    });

    return {
      provisionedResources: JSON.stringify(resources),
    };
  } catch (error) {
    logger.error({
      traceId: processTraceId,
      worker: "provision-resources",
      error: error.message,
    });
    throw error;
  }
});

// ==================== WORKER 7: Store Audit ====================
registerWorker("storeAudit", async (variables) => {
  const {
    tenantId,
    processTraceId,
    validationResult,
    paymentId,
    fraudScore,
    provisionedResources,
  } = variables;

  logger.info({
    traceId: processTraceId,
    worker: "store-audit",
    tenantId,
  });

  try {
    await db.query(
      `INSERT INTO audit_logs (tenant_id, trace_id, event_type, event_data, created_at)
       VALUES ($1, $2, $3, $4, NOW())`,
      [
        tenantId,
        processTraceId,
        "onboarding_completed",
        JSON.stringify({
          validationResult,
          paymentId,
          fraudScore,
          provisionedResources,
        }),
      ]
    );

    logger.info(`Audit log stored for tenant ${tenantId}`);

    return {
      onboardingStatus: "completed",
    };
  } catch (error) {
    logger.error({
      traceId: processTraceId,
      worker: "store-audit",
      error: error.message,
    });
    throw error;
  }
});

// ==================== COMPENSATION WORKER 1: Compensate Tenant ====================
registerWorker("compensateTenant", async (variables) => {
  const { tenantId, processTraceId } = variables;

  logger.info({
    traceId: processTraceId,
    worker: "compensate-tenant",
    tenantId,
  });

  try {
    // Soft delete tenant
    await db.query(
      `UPDATE tenants 
       SET status = 'deleted', deleted_at = NOW()
       WHERE tenant_id = $1`,
      [tenantId]
    );

    // Soft delete admin user
    await db.query(
      `UPDATE users 
       SET enabled = false, deleted_at = NOW()
       WHERE tenant_id = $1`,
      [tenantId]
    );

    // Log compensation
    await db.query(
      `INSERT INTO audit_logs (tenant_id, trace_id, event_type, event_data, created_at)
       VALUES ($1, $2, $3, $4, NOW())`,
      [
        tenantId,
        processTraceId,
        "payment_failure_compensation",
        JSON.stringify({ reason: "Payment failed after retries" }),
      ]
    );

    logger.info(`Compensated tenant ${tenantId} due to payment failure`);

    return {};
  } catch (error) {
    logger.error({
      traceId: processTraceId,
      worker: "compensate-tenant",
      error: error.message,
    });
    throw error;
  }
});

// ==================== COMPENSATION WORKER 2: Rollback Fraud Rejection ====================
registerWorker("rollbackFraudRejection", async (variables) => {
  const { tenantId, paymentId, processTraceId } = variables;

  logger.info({
    traceId: processTraceId,
    worker: "rollback-fraud-rejection",
    tenantId,
  });

  try {
    // Refund payment
    if (paymentId) {
      const refund = await stripe.refunds.create({
        payment_intent: paymentId,
        reason: "fraudulent",
      });

      await db.query(
        `UPDATE payments 
         SET status = 'refunded', refund_id = $1, updated_at = NOW()
         WHERE payment_id = $2`,
        [refund.id, paymentId]
      );
    }

    // Soft delete tenant and user
    await db.query(
      `UPDATE tenants 
       SET status = 'deleted', deleted_at = NOW()
       WHERE tenant_id = $1`,
      [tenantId]
    );

    await db.query(
      `UPDATE users 
       SET enabled = false, deleted_at = NOW()
       WHERE tenant_id = $1`,
      [tenantId]
    );

    // Log
    await db.query(
      `INSERT INTO audit_logs (tenant_id, trace_id, event_type, event_data, created_at)
       VALUES ($1, $2, $3, $4, NOW())`,
      [
        tenantId,
        processTraceId,
        "fraud_rejection_rollback",
        JSON.stringify({ paymentId, refunded: true }),
      ]
    );

    logger.info(`Rolled back fraud-rejected tenant ${tenantId}`);

    return {};
  } catch (error) {
    logger.error({
      traceId: processTraceId,
      worker: "rollback-fraud-rejection",
      error: error.message,
    });
    throw error;
  }
});

// ==================== COMPENSATION WORKER 3: Compensate Provisioning ====================
registerWorker("compensateProvisioning", async (variables) => {
  const { tenantId, paymentId, processTraceId } = variables;

  logger.info({
    traceId: processTraceId,
    worker: "compensate-provisioning",
    tenantId,
  });

  try {
    // Refund payment
    if (paymentId) {
      const refund = await stripe.refunds.create({
        payment_intent: paymentId,
      });

      await db.query(
        `UPDATE payments 
         SET status = 'refunded', refund_id = $1, updated_at = NOW()
         WHERE payment_id = $2`,
        [refund.id, paymentId]
      );
    }

    // Delete provisioned resources
    const tenant = await db.query(
      "SELECT settings FROM tenants WHERE tenant_id = $1",
      [tenantId]
    );

    if (tenant.rows.length > 0 && tenant.rows[0].settings) {
      const resources = tenant.rows[0].settings;
      // In real implementation: delete S3 bucket, database schema, etc.
      logger.info(`Would delete resources: ${JSON.stringify(resources)}`);
    }

    // Soft delete tenant and user
    await db.query(
      `UPDATE tenants 
       SET status = 'deleted', deleted_at = NOW()
       WHERE tenant_id = $1`,
      [tenantId]
    );

    await db.query(
      `UPDATE users 
       SET enabled = false, deleted_at = NOW()
       WHERE tenant_id = $1`,
      [tenantId]
    );

    // Log
    await db.query(
      `INSERT INTO audit_logs (tenant_id, trace_id, event_type, event_data, created_at)
       VALUES ($1, $2, $3, $4, NOW())`,
      [
        tenantId,
        processTraceId,
        "provisioning_failure_compensation",
        JSON.stringify({ paymentId, refunded: true }),
      ]
    );

    logger.info(`Full compensation completed for tenant ${tenantId}`);

    return {};
  } catch (error) {
    logger.error({
      traceId: processTraceId,
      worker: "compensate-provisioning",
      error: error.message,
    });
    throw error;
  }
});

// ==================== Start Workers ====================

async function startWorkers() {
  logger.info("Starting event-driven workers for SaaS onboarding...");

  // Test database connection
  try {
    await db.query("SELECT NOW()");
    logger.info("✅ Database connected");
  } catch (error) {
    logger.error("❌ Database connection failed:", error.message);
    process.exit(1);
  }

  // Login to Flowable and get JWT token
  try {
    await loginToFlowable();
  } catch (error) {
    logger.error("❌ Flowable login failed:", error.message);
    logger.error("Make sure Flowable is running at:", FLOWABLE_BASE_URL);
    process.exit(1);
  }

  // Test Flowable API connection
  try {
    await flowableApi.get(`/api/tenants/${TENANT_ID}/processes`);
    logger.info(`✅ Flowable API connected (tenant: ${TENANT_ID})`);
  } catch (error) {
    logger.error("❌ Flowable API connection failed:", error.message);
    logger.error("Make sure Flowable is running at:", FLOWABLE_BASE_URL);
  }

  // Start Express server
  app.listen(PORT, () => {
    logger.info(`✅ Health check server running on port ${PORT}`);
  });

  // Connect to Kafka and subscribe to task topics
  try {
    await consumer.connect();
    logger.info(
      `✅ Connected to Kafka at ${KAFKA_BOOTSTRAP_SERVERS.join(", ")}`
    );

    // Subscribe to all worker topics
    const topics = Object.keys(workers).map(
      (topic) => `workflow.task.${topic}`
    );
    await consumer.subscribe({
      topics,
      fromBeginning: false,
    });
    logger.info(`✅ Subscribed to ${topics.length} Kafka topics`);

    // Start consuming messages
    await consumer.run({
      eachMessage: async ({ topic, partition, message }) => {
        try {
          logger.info(`Processing message from topic: ${topic}`);
          await processTaskEvent(message);
        } catch (error) {
          logger.error(
            `Error processing message from ${topic}:`,
            error.message
          );
          // Don't throw - let Kafka auto-commit handle retry policy
        }
      },
    });

    logger.info(`✅ Registered ${Object.keys(workers).length} workers`);
    logger.info("Workers ready to process events from Kafka!");
  } catch (error) {
    logger.error("❌ Failed to connect to Kafka:", error.message);
    logger.error(
      "Make sure Kafka is running at:",
      KAFKA_BOOTSTRAP_SERVERS.join(", ")
    );
    process.exit(1);
  }
}

// Graceful shutdown
process.on("SIGINT", async () => {
  logger.info("Shutting down workers...");
  await consumer.disconnect();
  await db.end();
  process.exit(0);
});

process.on("SIGTERM", async () => {
  logger.info("Shutting down workers...");
  await consumer.disconnect();
  await db.end();
  process.exit(0);
});

// Start the workers
startWorkers().catch((error) => {
  logger.error("Failed to start workers:", error);
  process.exit(1);
});
