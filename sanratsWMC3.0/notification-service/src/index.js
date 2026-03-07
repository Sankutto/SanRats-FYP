require("dotenv").config();
const express = require("express");
const notificationRoutes = require("./routes/notificationRoutes");
const eventConsumer = require("./events/eventConsumer");
const logger = require("./utils/logger");

const app = express();
const PORT = process.env.PORT || 3002;

// Middleware
app.use(express.json());
app.use(express.urlencoded({ extended: true }));

// Request logging
app.use((req, res, next) => {
  logger.info(`${req.method} ${req.path}`);
  next();
});

// Routes
app.use("/api/v1", notificationRoutes);

// Error handling
app.use((err, req, res, next) => {
  logger.error("Unhandled error:", err);
  res.status(500).json({
    error: "Internal server error",
    message: err.message,
  });
});

// Start server
app.listen(PORT, async () => {
  logger.info(`Notification Service running on port ${PORT}`);

  try {
    // Initialize event consumer
    await eventConsumer.initialize();
    logger.info("Event consumer initialized successfully");
  } catch (error) {
    logger.error("Failed to initialize event consumer:", error);
    process.exit(1);
  }
});

// Graceful shutdown
process.on("SIGTERM", async () => {
  logger.info("SIGTERM received, shutting down gracefully");
  await eventConsumer.shutdown();
  process.exit(0);
});

process.on("SIGINT", async () => {
  logger.info("SIGINT received, shutting down gracefully");
  await eventConsumer.shutdown();
  process.exit(0);
});
