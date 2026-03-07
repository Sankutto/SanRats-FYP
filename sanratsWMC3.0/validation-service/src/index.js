require("dotenv").config();
const express = require("express");
const validationRoutes = require("./routes/validationRoutes");
const eventConsumer = require("./events/eventConsumer");
const logger = require("./utils/logger");

const app = express();
const PORT = process.env.PORT || 3001;

// Middleware
app.use(express.json());
app.use(express.urlencoded({ extended: true }));

// Logging middleware
app.use((req, res, next) => {
  logger.info(`${req.method} ${req.path}`);
  next();
});

// Routes
app.use("/api/v1", validationRoutes);

// Error handling
app.use((err, req, res, next) => {
  logger.error("Unhandled error:", err);
  res.status(500).json({
    error: "Internal server error",
    message: err.message,
  });
});

// Start server only after RabbitMQ is ready
async function startServer() {
  try {
    // First, connect to RabbitMQ and start consumer
    logger.info("Connecting to RabbitMQ...");
    await eventConsumer.start();
    logger.info("Event consumer started successfully");

    // Then start the HTTP server
    app.listen(PORT, () => {
      logger.info(`Validation Service started on port ${PORT}`);
    });
  } catch (error) {
    logger.error("Failed to start service:", error);
    process.exit(1);
  }
}

// Start the application
startServer();

// Graceful shutdown
process.on("SIGTERM", () => {
  logger.info("SIGTERM received, shutting down gracefully");
  process.exit(0);
});
