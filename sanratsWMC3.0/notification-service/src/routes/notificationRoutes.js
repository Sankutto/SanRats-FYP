const express = require("express");
const router = express.Router();
const notificationController = require("../controllers/notificationController");

// Health check
router.get(
  "/health",
  notificationController.healthCheck.bind(notificationController)
);

// Send notification
router.post(
  "/notify",
  notificationController.sendNotification.bind(notificationController)
);

// Get notification history
router.get(
  "/history/:tenantId",
  notificationController.getNotificationHistory.bind(notificationController)
);

// Update notification template
router.put(
  "/templates/:templateName",
  notificationController.updateTemplate.bind(notificationController)
);

module.exports = router;
