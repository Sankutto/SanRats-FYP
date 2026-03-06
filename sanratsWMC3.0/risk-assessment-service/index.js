const express = require("express");
const bodyParser = require("body-parser");

const app = express();
const PORT = process.env.PORT || 3004;

app.use(bodyParser.json());

app.post("/assess", async (req, res) => {
  const {
    processInstanceId,
    tenantId,
    activityId,
    variables,
    amount: directAmount,
    department: directDept,
    fraudScore: directFraudScore,
  } = req.body;

  // Handle both nested variables and flattened structure
  const amount =
    parseFloat(directAmount || variables?.amount || req.body.amount) || 0;
  const department =
    directDept || variables?.department || req.body.department || "";
  const fraudScore =
    parseFloat(
      directFraudScore || variables?.fraudScore || req.body.fraudScore
    ) || 0;

  console.log(`📊 Risk Assessment Request:`);
  console.log(`  Process: ${processInstanceId}`);
  console.log(`  Tenant: ${tenantId}`);
  console.log(`  Amount: $${amount}`);

  // Simulate risk assessment logic

  // Calculate financial risk score (1-10)
  let riskScore = 1;

  if (amount > 100000) riskScore = 9;
  else if (amount > 50000) riskScore = 7;
  else if (amount > 20000) riskScore = 5;
  else if (amount > 10000) riskScore = 4;
  else if (amount > 5000) riskScore = 3;
  else riskScore = 2;

  // Adjust based on fraud score
  if (fraudScore > 0.5) riskScore = Math.min(10, riskScore + 2);

  // Adjust based on department
  if (department === "Finance") riskScore = Math.max(1, riskScore - 1);
  if (department === "External") riskScore = Math.min(10, riskScore + 1);

  const riskLevel =
    riskScore >= 8
      ? "CRITICAL"
      : riskScore >= 6
      ? "HIGH"
      : riskScore >= 4
      ? "MEDIUM"
      : "LOW";

  const requiresExecutiveApproval = riskScore >= 7;

  // Simulate processing time
  await new Promise((resolve) =>
    setTimeout(resolve, 150 + Math.random() * 150)
  );

  const response = {
    variables: {
      riskScore: riskScore,
      riskLevel: riskLevel,
      requiresExecutiveApproval: requiresExecutiveApproval,
      riskAssessmentTimestamp: new Date().toISOString(),
    },
  };

  console.log(
    `  ✅ Result: Score=${riskScore}/10, Level=${riskLevel}, Executive=${requiresExecutiveApproval}`
  );

  res.json(response);
});

app.get("/health", (req, res) => {
  res.json({ status: "UP", service: "risk-assessment" });
});

app.listen(PORT, () => {
  console.log(`📊 Risk Assessment Service running on port ${PORT}`);
});
