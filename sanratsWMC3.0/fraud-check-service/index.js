const express = require("express");
const bodyParser = require("body-parser");

const app = express();
const PORT = process.env.PORT || 3003;

app.use(bodyParser.json());

app.post("/check", async (req, res) => {
  const {
    processInstanceId,
    tenantId,
    activityId,
    variables,
    amount: directAmount,
    department: directDept,
  } = req.body;

  // Handle both nested variables and flattened structure
  const amount =
    parseFloat(directAmount || variables?.amount || req.body.amount) || 0;
  const department =
    directDept || variables?.department || req.body.department || "";

  console.log(`🔍 Fraud Check Request:`);
  console.log(`  Process: ${processInstanceId}`);
  console.log(`  Tenant: ${tenantId}`);
  console.log(`  Amount: $${amount}`);

  // Simulate fraud detection logic

  // Calculate fraud score (0-1, lower is better)
  let fraudScore = 0;

  if (amount > 50000) fraudScore += 0.3;
  else if (amount > 20000) fraudScore += 0.15;
  else if (amount > 10000) fraudScore += 0.08;

  if (department === "External") fraudScore += 0.2;

  // Random factor to simulate AI model
  fraudScore += Math.random() * 0.15;

  const fraudulent = fraudScore > 0.7;
  const riskLevel =
    fraudScore > 0.5 ? "HIGH" : fraudScore > 0.3 ? "MEDIUM" : "LOW";

  // Simulate processing time
  await new Promise((resolve) =>
    setTimeout(resolve, 100 + Math.random() * 200)
  );

  const response = {
    variables: {
      fraudScore: fraudScore.toFixed(2),
      fraudulent: fraudulent,
      fraudRiskLevel: riskLevel,
      fraudCheckTimestamp: new Date().toISOString(),
    },
  };

  console.log(
    `  ✅ Result: Score=${fraudScore.toFixed(
      2
    )}, Risk=${riskLevel}, Fraudulent=${fraudulent}`
  );

  res.json(response);
});

app.get("/health", (req, res) => {
  res.json({ status: "UP", service: "fraud-check" });
});

app.listen(PORT, () => {
  console.log(`🛡️  Fraud Check Service running on port ${PORT}`);
});
