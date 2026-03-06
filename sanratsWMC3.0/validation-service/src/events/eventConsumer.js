const rabbitmq = require("../config/rabbitmq");
const validationService = require("../services/validationService");
const logger = require("../utils/logger");

class EventConsumer {
  async start() {
    await rabbitmq.connect();
    await this.consumeValidationRequests();
  }

  async consumeValidationRequests() {
    await rabbitmq.consume(
      rabbitmq.queues.VALIDATION_REQUESTS,
      async (message) => {
        logger.info("Received validation request:", message);

        try {
          const {
            tenantId,
            amount,
            department,
            requestType,
            metadata,
            correlationId,
          } = message;

          // Perform validation
          const result = await validationService.validateBudget({
            tenantId,
            amount,
            department,
            requestType,
            metadata,
          });

          // Publish result back to workflow
          await rabbitmq.publish(
            rabbitmq.exchanges.VALIDATION_EVENTS,
            `validation.result.${tenantId}`,
            {
              correlationId,
              ...result,
            }
          );

          logger.info(`Validation completed for correlation: ${correlationId}`);
        } catch (error) {
          logger.error("Error processing validation request:", error);

          // Publish error event
          await rabbitmq.publish(
            rabbitmq.exchanges.VALIDATION_EVENTS,
            `validation.error.${message.tenantId}`,
            {
              correlationId: message.correlationId,
              error: error.message,
              timestamp: new Date().toISOString(),
            }
          );
        }
      }
    );
  }
}

module.exports = new EventConsumer();
