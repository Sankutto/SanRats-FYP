const logger = require("../utils/logger");

class NotificationService {
  constructor() {
    this.notificationHistory = [];
    this.templates = {
      "approval-needed": {
        subject: "Approval Required: {{requestType}}",
        body: "Dear {{approverName}},\n\nA new {{requestType}} request requires your approval.\nAmount: {{amount}}\nDepartment: {{department}}\n\nPlease review and approve.",
      },
      "approval-completed": {
        subject: "Request Approved: {{requestType}}",
        body: "Your {{requestType}} request has been {{decision}}.\nAmount: {{amount}}\nApproved by: {{approverName}}",
      },
      "budget-exceeded": {
        subject: "Budget Limit Exceeded",
        body: "The requested amount {{amount}} exceeds the maximum allowed limit.",
      },
    };
  }

  async sendNotification(notificationRequest) {
    const {
      tenantId,
      recipientEmail,
      templateName,
      data,
      priority = "normal",
      metadata = {},
    } = notificationRequest;

    logger.info(
      `Sending notification to ${recipientEmail} for tenant: ${tenantId}`
    );

    // Get template
    const template =
      this.templates[templateName] || this.templates["approval-needed"];

    // Render template
    const notification = {
      notificationId: this.generateNotificationId(),
      tenantId,
      recipientEmail,
      subject: this.renderTemplate(template.subject, data),
      body: this.renderTemplate(template.body, data),
      priority,
      status: "sent",
      sentAt: new Date().toISOString(),
      metadata,
    };

    // In production, this would send actual email
    // For now, just log it
    logger.info(`Notification sent: ${notification.subject}`);
    logger.debug("Notification body:", notification.body);

    // Store in history
    this.notificationHistory.push(notification);

    // Simulate email sending delay
    await this.simulateSending();

    return notification;
  }

  renderTemplate(template, data) {
    return template.replace(/\{\{(\w+)\}\}/g, (match, key) => {
      return data[key] || match;
    });
  }

  async sendEmail(to, subject, body) {
    // Mock email sending
    // In production, use nodemailer or similar
    logger.info(`Email to ${to}: ${subject}`);
    return {
      success: true,
      messageId: this.generateNotificationId(),
    };
  }

  async simulateSending() {
    return new Promise((resolve) => setTimeout(resolve, 200));
  }

  generateNotificationId() {
    return `NOTIF-${Date.now()}-${Math.random().toString(36).substr(2, 9)}`;
  }

  async getNotificationHistory(tenantId, limit = 50) {
    return this.notificationHistory
      .filter((n) => n.tenantId === tenantId)
      .slice(-limit);
  }

  async updateTemplate(templateName, template) {
    this.templates[templateName] = template;
    logger.info(`Updated template: ${templateName}`);
    return { success: true, templateName, template };
  }
}

module.exports = new NotificationService();
