const validationService = require("../services/validationService");
const logger = require("../utils/logger");

class ValidationController {
  async validateBudget(req, res) {
    try {
      const tenantId = req.headers["x-tenant-id"] || req.body.tenantId;
      const {
        amount,
        department,
        requestType,
        currency = "USD",
        metadata = {},
      } = req.body;

      if (!tenantId || amount === undefined) {
        return res.status(400).json({
          error: "Missing required fields: tenantId, amount",
        });
      }

      const validationRequest = {
        tenantId,
        amount,
        department,
        requestType,
        currency,
        metadata: {
          ...metadata,
          userId: req.headers["x-user-id"],
          processInstanceId: req.headers["x-process-instance-id"],
        },
      };

      const result = await validationService.validateBudget(validationRequest);

      res.status(200).json(result);
    } catch (error) {
      logger.error("Error in validateBudget:", error);
      res.status(500).json({
        error: "Internal server error",
        message: error.message,
      });
    }
  }

  async getTenantRules(req, res) {
    try {
      const { tenantId } = req.params;
      const rules = validationService.getTenantRules(tenantId);

      res.status(200).json({
        tenantId,
        rules,
      });
    } catch (error) {
      logger.error("Error in getTenantRules:", error);
      res.status(500).json({
        error: "Internal server error",
        message: error.message,
      });
    }
  }

  async updateTenantRules(req, res) {
    try {
      const { tenantId } = req.params;
      const rules = req.body;

      const result = await validationService.updateTenantRules(tenantId, rules);

      res.status(200).json(result);
    } catch (error) {
      logger.error("Error in updateTenantRules:", error);
      res.status(500).json({
        error: "Internal server error",
        message: error.message,
      });
    }
  }

  async healthCheck(req, res) {
    res.status(200).json({
      service: process.env.SERVICE_NAME,
      status: "healthy",
      timestamp: new Date().toISOString(),
    });
  }
}

module.exports = new ValidationController();
