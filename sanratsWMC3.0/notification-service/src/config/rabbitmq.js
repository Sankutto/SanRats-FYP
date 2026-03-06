const amqp = require("amqplib");
const logger = require("../utils/logger");

class RabbitMQClient {
  constructor() {
    this.connection = null;
    this.channel = null;
    this.exchanges = {
      WORKFLOW_EVENTS: "workflow.events",
      NOTIFICATION_EVENTS: "notification.events",
    };
    this.queues = {
      NOTIFICATION_REQUESTS: "notification.requests",
      NOTIFICATION_STATUS: "notification.status",
    };
  }

  async connect() {
    try {
      const rabbitUrl = process.env.RABBITMQ_URL || "amqp://localhost:5672";
      this.connection = await amqp.connect(rabbitUrl);
      this.channel = await this.connection.createChannel();

      // Setup exchanges
      await this.channel.assertExchange(
        this.exchanges.WORKFLOW_EVENTS,
        "topic",
        { durable: true }
      );
      await this.channel.assertExchange(
        this.exchanges.NOTIFICATION_EVENTS,
        "topic",
        { durable: true }
      );

      // Setup queues
      await this.channel.assertQueue(this.queues.NOTIFICATION_REQUESTS, {
        durable: true,
      });
      await this.channel.assertQueue(this.queues.NOTIFICATION_STATUS, {
        durable: true,
      });

      // Bind queues to exchanges
      await this.channel.bindQueue(
        this.queues.NOTIFICATION_REQUESTS,
        this.exchanges.WORKFLOW_EVENTS,
        "notification.send.#"
      );

      logger.info("RabbitMQ connected successfully");

      this.connection.on("error", (err) => {
        logger.error("RabbitMQ connection error:", err);
      });

      this.connection.on("close", () => {
        logger.warn("RabbitMQ connection closed. Reconnecting...");
        setTimeout(() => this.connect(), 5000);
      });
    } catch (error) {
      logger.error("Failed to connect to RabbitMQ:", error);
      setTimeout(() => this.connect(), 5000);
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
            this.channel.nack(msg, false, false);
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
