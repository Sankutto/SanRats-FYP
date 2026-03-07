const amqp = require("amqplib");
const logger = require("../utils/logger");

class RabbitMQClient {
  constructor() {
    this.connection = null;
    this.channel = null;
    this.exchanges = {
      WORKFLOW_EVENTS: "workflow.events",
      VALIDATION_EVENTS: "validation.events",
    };
    this.queues = {
      VALIDATION_REQUESTS: "validation.requests",
      VALIDATION_RESULTS: "validation.results",
    };
  }

  async connect() {
    try {
      const rabbitUrl = process.env.RABBITMQ_URL || "amqp://localhost:5672";

      // Wait for connection to be established
      this.connection = await amqp.connect(rabbitUrl);
      this.channel = await this.connection.createChannel();

      // Setup exchanges
      await this.channel.assertExchange(
        this.exchanges.WORKFLOW_EVENTS,
        "topic",
        { durable: true }
      );
      await this.channel.assertExchange(
        this.exchanges.VALIDATION_EVENTS,
        "topic",
        { durable: true }
      );

      // Setup queues
      await this.channel.assertQueue(this.queues.VALIDATION_REQUESTS, {
        durable: true,
      });
      await this.channel.assertQueue(this.queues.VALIDATION_RESULTS, {
        durable: true,
      });

      // Bind queues to exchanges
      await this.channel.bindQueue(
        this.queues.VALIDATION_REQUESTS,
        this.exchanges.WORKFLOW_EVENTS,
        "validation.request.#"
      );

      logger.info("RabbitMQ connected successfully");

      // Setup error handlers after successful connection
      this.connection.on("error", (err) => {
        logger.error("RabbitMQ connection error:", err);
      });

      this.connection.on("close", () => {
        logger.warn("RabbitMQ connection closed. Reconnecting...");
        setTimeout(() => this.connect(), 5000);
      });

      return true; // Indicate successful connection
    } catch (error) {
      logger.error("Failed to connect to RabbitMQ:", error);
      // Retry after delay
      await new Promise((resolve) => setTimeout(resolve, 5000));
      return this.connect(); // Retry recursively
    }
  }

  async publish(exchange, routingKey, message) {
    try {
      if (!this.channel) {
        throw new Error("RabbitMQ channel not initialized");
      }

      const content = Buffer.from(JSON.stringify(message));
      this.channel.publish(exchange, routingKey, content, {
        persistent: true,
        timestamp: Date.now(),
        contentType: "application/json",
      });

      logger.info(`Published message to ${exchange} with key ${routingKey}`);
    } catch (error) {
      logger.error("Failed to publish message:", error);
      throw error;
    }
  }

  async consume(queue, callback) {
    try {
      if (!this.channel) {
        throw new Error("RabbitMQ channel not initialized");
      }

      await this.channel.consume(queue, async (msg) => {
        if (msg) {
          try {
            const content = JSON.parse(msg.content.toString());
            await callback(content, msg);
            this.channel.ack(msg);
          } catch (error) {
            logger.error("Error processing message:", error);
            this.channel.nack(msg, false, false); // Don't requeue
          }
        }
      });

      logger.info(`Started consuming from queue: ${queue}`);
    } catch (error) {
      logger.error("Failed to consume messages:", error);
      throw error;
    }
  }

  async close() {
    try {
      if (this.channel) await this.channel.close();
      if (this.connection) await this.connection.close();
      logger.info("RabbitMQ connection closed");
    } catch (error) {
      logger.error("Error closing RabbitMQ connection:", error);
    }
  }
}

module.exports = new RabbitMQClient();
