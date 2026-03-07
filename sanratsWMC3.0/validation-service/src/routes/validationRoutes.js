const express = require("express");
const validationController = require("../controllers/validationController");

const router = express.Router();

// Health check
router.get(
  "/health",
  validationController.healthCheck.bind(validationController)
);

// Validation endpoints
router.post(
  "/validate",
  validationController.validateBudget.bind(validationController)
);

// Tenant rules management
router.get(
  "/rules/:tenantId",
  validationController.getTenantRules.bind(validationController)
);
router.put(
  "/rules/:tenantId",
  validationController.updateTenantRules.bind(validationController)
);

module.exports = router;
