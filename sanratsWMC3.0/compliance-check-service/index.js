const express = require("express");
const bodyParser = require("body-parser");

const app = express();
const PORT = process.env.PORT || 3005;

app.use(bodyParser.json());

app.post("/verify", async (req, res) => {
  const { processInstanceId, tenantId, activityId, variables } = req.body;

  console.log(`⚖️  Compliance Check Request:`);
  console.log(`  Process: ${processInstanceId}`);
  console.log(`  Tenant: ${tenantId}`);
  console.log(`  Amount: $${variables.amount || "N/A"}`);

  // Simulate compliance verification logic
  const amount = parseFloat(variables.amount) || 0;
  const department = variables.department || "";
  const requestType = variables.requestType || "";

  // Check applicable regulations
  const regulations = [];

  if (amount > 10000) regulations.push("SOX"); // Sarbanes-Oxley
  if (amount > 15000) regulations.push("GDPR"); // Data protection
  if (amount > 25000) regulations.push("AML"); // Anti-Money Laundering
  if (department === "Finance") regulations.push("FINRA");
  if (requestType.includes("Capital")) regulations.push("GAAP");

  // Simulate compliance checks
  let compliant = true;
  const violations = [];

  // Random compliance check (90% pass rate)
  if (Math.random() > 0.9) {
    compliant = false;
    violations.push("Documentation incomplete");
  }

  // Amount-based checks
  if (amount > 50000 && !variables.approverEmail) {
    compliant = false;
    violations.push("Missing executive approval for high-value request");
  }

  const requiresAudit = amount > 20000;
  const requiresLegalReview = amount > 50000;

  // Simulate processing time
  await new Promise((resolve) =>
    setTimeout(resolve, 200 + Math.random() * 300)
  );

  const response = {
    variables: {
      compliant: compliant,
      complianceViolations:
        violations.length > 0 ? violations.join(", ") : "None",
      applicableRegulations: regulations.join(", "),
      requiresAudit: requiresAudit,
      requiresLegalReview: requiresLegalReview,
      complianceCheckTimestamp: new Date().toISOString(),
    },
  };

  console.log(
    `  ✅ Result: Compliant=${compliant}, Regulations=[${regulations.join(
      ", "
    )}]`
  );
  if (violations.length > 0) {
    console.log(`  ⚠️  Violations: ${violations.join(", ")}`);
  }

  res.json(response);
});

app.get("/health", (req, res) => {
  res.json({ status: "UP", service: "compliance-check" });
});

app.listen(PORT, () => {
  console.log(`⚖️  Compliance Check Service running on port ${PORT}`);
});
