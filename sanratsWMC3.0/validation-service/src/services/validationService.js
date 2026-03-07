const logger = require("../utils/logger");

class ValidationService {
  constructor() {
    // Tenant-specific validation rules (in real app, this would be in database)
    this.tenantRules = {
      "tenant-001": {
        maxAmount: 5000,
        requiresApproval: true,
        approvalThreshold: 1000,
      },
      "tenant-002": {
        maxAmount: 10000,
        requiresApproval: false,
        approvalThreshold: 5000,
      },
      default: {
        maxAmount: 2000,
        requiresApproval: true,
        approvalThreshold: 500,
      },
    };
  }

  async validateBudget(validationRequest) {
    const { tenantId, amount, department, requestType, metadata } =
      validationRequest;

    logger.info(`Validating budget for tenant: ${tenantId}, amount: ${amount}`);

    // Get tenant-specific rules
    const rules = this.tenantRules[tenantId] || this.tenantRules.default;

    // Perform validation
    const isValid = amount <= rules.maxAmount;
    const needsApproval =
      rules.requiresApproval && amount > rules.approvalThreshold;

    // Calculate risk level
    const riskLevel = this.calculateRiskLevel(amount, rules.maxAmount);

    // Simulate processing time
    await this.simulateProcessing();

    const result = {
      validationId: this.generateValidationId(),
      tenantId,
      budgetValid: isValid,
      needsApproval,
      maxAllowed: rules.maxAmount,
      riskLevel,
      message: isValid
        ? "Budget validation passed"
        : `Budget exceeds maximum allowed amount of ${rules.maxAmount}`,
      validatedAt: new Date().toISOString(),
      validatedBy: process.env.SERVICE_NAME,
      metadata: {
        department,
        requestType,
        originalAmount: amount,
        ...metadata,
      },
    };

    logger.info(
      `Validation result for ${tenantId}: ${
        result.budgetValid ? "PASS" : "FAIL"
      }`
    );

    return result;
  }

  calculateRiskLevel(amount, maxAmount) {
    const ratio = amount / maxAmount;
    if (ratio <= 0.3) return "LOW";
    if (ratio <= 0.7) return "MEDIUM";
    return "HIGH";
  }

  async simulateProcessing() {
    // Simulate async processing
    return new Promise((resolve) => setTimeout(resolve, 100));
  }

  generateValidationId() {
    return `VAL-${Date.now()}-${Math.random().toString(36).substr(2, 9)}`;
  }

  async updateTenantRules(tenantId, rules) {
    // In real app, this would update database
    this.tenantRules[tenantId] = rules;
    logger.info(`Updated rules for tenant: ${tenantId}`);
    return { success: true, tenantId, rules };
  }

  getTenantRules(tenantId) {
    return this.tenantRules[tenantId] || this.tenantRules.default;
  }
}

module.exports = new ValidationService();
