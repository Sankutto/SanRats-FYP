const rabbitmq = require("../config/rabbitmq");
const notificationService = require("../services/notificationService");
const logger = require("../utils/logger");

class NotificationEventConsumer {
  async initialize() {
    try {
      await rabbitmq.connect();
      logger.info("RabbitMQ connected, starting notification event consumer");
      await this.consumeNotificationRequests();
    } catch (error) {
      logger.error("Failed to initialize notification consumer:", error);
      throw error;
    }
  }

  async consumeNotificationRequests() {
    await rabbitmq.consume(
      rabbitmq.queues.NOTIFICATION_REQUESTS,
      async (message) => {
        try {
          logger.info("Received notification request:", message);

          const {
            tenantId,
            recipientEmail,
            templateName,
            data,
            priority,
            correlationId,
            metadata,
          } = message;

          // Send notification
          const notification = await notificationService.sendNotification({
            tenantId,
            recipientEmail,
            templateName,
            data,
            priority: priority || "normal",
            metadata: {
              ...metadata,
              correlationId,
              sentVia: "event",
            },
          });

          // Publish status back
          await rabbitmq.publish(
            rabbitmq.exchanges.NOTIFICATION_EVENTS,
            `notification.status.${tenantId}`,
            {
              correlationId,
              notificationId: notification.notificationId,
              status: "sent",
              sentAt: notification.sentAt,
              recipientEmail: notification.recipientEmail,
            }
          );

          logger.info(
            `Notification sent and status published for correlation: ${correlationId}`
          );
        } catch (error) {
          logger.error("Error processing notification request:", error);

          // Publish error event
          await rabbitmq.publish(
            rabbitmq.exchanges.NOTIFICATION_EVENTS,
            `notification.error.${message.tenantId}`,
            {
              correlationId: message.correlationId,
              error: error.message,
              timestamp: new Date().toISOString(),
            }
          );
        }
      }
    );

    logger.info(
      `Consuming notification requests from queue: ${rabbitmq.queues.NOTIFICATION_REQUESTS}`
    );
  }

  async shutdown() {
    await rabbitmq.close();
    logger.info("Notification event consumer shut down");
  }
}

module.exports = new NotificationEventConsumer();
