const notificationService = require("../services/notificationService");
const logger = require("../utils/logger");

class NotificationController {
  async sendNotification(req, res) {
    try {
      const tenantId = req.headers["x-tenant-id"];
      const userId = req.headers["x-user-id"];
      const processInstanceId = req.headers["x-process-instance-id"];

      if (!tenantId) {
        return res.status(400).json({
          error: "Tenant ID required in x-tenant-id header",
        });
      }

      const { recipientEmail, templateName, data, priority } = req.body;

      if (!recipientEmail || !templateName) {
        return res.status(400).json({
          error: "recipientEmail and templateName are required",
        });
      }

      const notification = await notificationService.sendNotification({
        tenantId,
        recipientEmail,
        templateName,
        data: data || {},
        priority: priority || "normal",
        metadata: {
          userId,
          processInstanceId,
          sentVia: "http",
        },
      });

      logger.info(
        `Notification sent successfully: ${notification.notificationId}`
      );

      res.status(200).json({
        success: true,
        notification,
      });
    } catch (error) {
      logger.error("Error sending notification:", error);
      res.status(500).json({
        error: "Failed to send notification",
        message: error.message,
      });
    }
  }

  async getNotificationHistory(req, res) {
    try {
      const tenantId = req.params.tenantId;
      const limit = parseInt(req.query.limit) || 50;

      const history = await notificationService.getNotificationHistory(
        tenantId,
        limit
      );

      res.status(200).json({
        success: true,
        count: history.length,
        notifications: history,
      });
    } catch (error) {
      logger.error("Error fetching notification history:", error);
      res.status(500).json({
        error: "Failed to fetch notification history",
        message: error.message,
      });
    }
  }

  async updateTemplate(req, res) {
    try {
      const { templateName } = req.params;
      const { subject, body } = req.body;

      if (!subject || !body) {
        return res.status(400).json({
          error: "subject and body are required",
        });
      }

      const result = await notificationService.updateTemplate(templateName, {
        subject,
        body,
      });

      res.status(200).json({
        success: true,
        result,
      });
    } catch (error) {
      logger.error("Error updating template:", error);
      res.status(500).json({
        error: "Failed to update template",
        message: error.message,
      });
    }
  }

  async healthCheck(req, res) {
    res.status(200).json({
      status: "healthy",
      service: "notification-service",
      timestamp: new Date().toISOString(),
    });
  }
}

module.exports = new NotificationController();
