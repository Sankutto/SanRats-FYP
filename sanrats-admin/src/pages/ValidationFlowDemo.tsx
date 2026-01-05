import React, { useState } from "react";
import {
  Card,
  Button,
  Space,
  Typography,
  Tag,
  Alert,
  Divider,
  Row,
  Col,
  Badge,
  Timeline,
  Collapse,
  message,
} from "antd";
import {
  CheckCircleOutlined,
  CloseCircleOutlined,
  PlayCircleOutlined,
  ReloadOutlined,
  ThunderboltOutlined,
  ApiOutlined,
} from "@ant-design/icons";

const { Title, Text, Paragraph } = Typography;
const { Panel } = Collapse;

interface TestScenario {
  id: string;
  name: string;
  description: string;
  category: "success" | "reject-headers" | "reject-customization" | "security";
  tenantId: string;
  customizationId?: string;
  endpoint: string;
  expectedStatus: number;
  expectedCode?: string;
}

interface TestResult {
  scenario: TestScenario;
  status: number;
  responseCode?: string;
  responseBody: any;
  passed: boolean;
  timestamp: string;
  duration: number;
}

const ValidationFlowDemo: React.FC = () => {
  const [loading, setLoading] = useState(false);
  const [results, setResults] = useState<TestResult[]>([]);
  const [currentTest, setCurrentTest] = useState<string | null>(null);

  const baseUrl =
    import.meta.env.VITE_MIDDLEWARE_URL || "http://localhost:8080";

  // Predefined test scenarios
  const scenarios: TestScenario[] = [
    // SUCCESS FLOWS - Using /health endpoint to show 200 OK responses
    {
      id: "success-1",
      name: "Default Tenant - Health Check",
      description:
        "Health check should work for all tenants without customization",
      category: "success",
      tenantId: "default-tenant",
      endpoint: "/health",
      expectedStatus: 200,
    },
    {
      id: "success-2",
      name: "Default Tenant - Validation Passed",
      description:
        "Default tenant accessing employee endpoint - validation success!",
      category: "success",
      tenantId: "default-tenant",
      endpoint: "/api/v1/proxy/employees",
      expectedStatus: 200,
    },
    {
      id: "success-3",
      name: "Custom Tenant - Valid CUST-001",
      description:
        "Custom tenant with valid CUST-001 accesses employee endpoint",
      category: "success",
      tenantId: "custom-tenant",
      customizationId: "CUST-001",
      endpoint: "/api/v1/proxy/employees",
      expectedStatus: 200,
    },
    {
      id: "success-4",
      name: "Custom Tenant - Valid CUST-002",
      description:
        "Custom tenant with valid CUST-002 accesses employee endpoint",
      category: "success",
      tenantId: "custom-tenant",
      customizationId: "CUST-002",
      endpoint: "/api/v1/proxy/employees",
      expectedStatus: 200,
    },

    // REJECT FLOWS: CUSTOMIZATION VALIDATION
    {
      id: "reject-cust-1",
      name: "Missing Customization ID",
      description: "Custom tenant WITHOUT required customization ID",
      category: "reject-customization",
      tenantId: "custom-tenant",
      endpoint: "/api/v1/proxy/employees",
      expectedStatus: 400,
      expectedCode: "CUSTOMIZATION_ID_REQUIRED",
    },
    {
      id: "reject-cust-2",
      name: "Invalid Customization ID",
      description: "Custom tenant with non-existent customization",
      category: "reject-customization",
      tenantId: "custom-tenant",
      customizationId: "INVALID-CUST",
      endpoint: "/api/v1/proxy/employees",
      expectedStatus: 401,
      expectedCode: "INVALID_CUSTOMIZATION_ID",
    },
    {
      id: "reject-cust-3",
      name: "Unwanted Customization",
      description: "Default tenant trying to use customization",
      category: "reject-customization",
      tenantId: "default-tenant",
      customizationId: "CUST-001",
      endpoint: "/api/v1/proxy/employees",
      expectedStatus: 400,
      expectedCode: "CUSTOMIZATION_NOT_SUPPORTED",
    },
    {
      id: "reject-cust-4",
      name: "Wrong Customization",
      description: "Tenant using customization not assigned to them",
      category: "reject-customization",
      tenantId: "custom-tenant",
      customizationId: "CUST-999",
      endpoint: "/api/v1/proxy/employees",
      expectedStatus: 401,
      expectedCode: "INVALID_CUSTOMIZATION_ID",
    },

    // SECURITY TESTS
    {
      id: "security-1",
      name: "SQL Injection - Tenant ID",
      description: "Attempt SQL injection through tenant ID",
      category: "security",
      tenantId: "' OR '1'='1",
      endpoint: "/api/v1/proxy/employees",
      expectedStatus: 404,
      expectedCode: "ROUTE_NOT_FOUND",
    },
    {
      id: "security-2",
      name: "SQL Injection - Customization",
      description: "Attempt SQL injection through customization ID",
      category: "security",
      tenantId: "custom-tenant",
      customizationId: "'; DROP TABLE tenants--",
      endpoint: "/api/v1/proxy/employees",
      expectedStatus: 401,
      expectedCode: "INVALID_CUSTOMIZATION_ID",
    },
  ];

  const runTest = async (scenario: TestScenario): Promise<TestResult> => {
    const startTime = Date.now();
    const headers: Record<string, string> = {
      "X-Tenant-ID": scenario.tenantId,
    };
    if (scenario.customizationId) {
      headers["X-Customization-ID"] = scenario.customizationId;
    }

    try {
      const response = await fetch(`${baseUrl}${scenario.endpoint}`, {
        method: "GET",
        headers,
      });

      const duration = Date.now() - startTime;
      let responseBody: any = {};

      // Clone response before reading to allow multiple reads if needed
      const contentType = response.headers.get("content-type");

      try {
        if (contentType && contentType.includes("application/json")) {
          responseBody = await response.json();
        } else {
          const text = await response.text();
          responseBody = text ? { raw: text } : { message: "Empty response" };
        }
      } catch (e) {
        responseBody = {
          error: "Failed to parse response",
          details: String(e),
        };
      }

      const passed =
        response.status === scenario.expectedStatus &&
        (!scenario.expectedCode || responseBody.code === scenario.expectedCode);

      return {
        scenario,
        status: response.status,
        responseCode: responseBody.code,
        responseBody,
        passed,
        timestamp: new Date().toISOString(),
        duration,
      };
    } catch (error: any) {
      const duration = Date.now() - startTime;
      return {
        scenario,
        status: 0,
        responseBody: { error: error.message },
        passed: false,
        timestamp: new Date().toISOString(),
        duration,
      };
    }
  };

  const runSingleTest = async (scenario: TestScenario) => {
    setCurrentTest(scenario.id);
    setLoading(true);
    try {
      const result = await runTest(scenario);
      setResults((prev) => [result, ...prev]);
      message.success(
        result.passed
          ? "Test passed successfully!"
          : "Test completed with failures"
      );
    } catch (error) {
      message.error("Test failed with error");
    } finally {
      setLoading(false);
      setCurrentTest(null);
    }
  };

  const runAllTests = async () => {
    setLoading(true);
    setResults([]);
    setCurrentTest("all");

    try {
      for (const scenario of scenarios) {
        const result = await runTest(scenario);
        setResults((prev) => [...prev, result]);
        await new Promise((resolve) => setTimeout(resolve, 500)); // Delay between tests
      }
      message.success("All tests completed!");
    } catch (error) {
      message.error("Test suite failed");
    } finally {
      setLoading(false);
      setCurrentTest(null);
    }
  };

  const clearResults = () => {
    setResults([]);
    message.info("Results cleared");
  };

  const getCategoryColor = (category: string) => {
    switch (category) {
      case "success":
        return "green";
      case "reject-customization":
        return "orange";
      case "reject-headers":
        return "red";
      case "security":
        return "purple";
      default:
        return "default";
    }
  };

  const getCategoryLabel = (category: string) => {
    switch (category) {
      case "success":
        return "Success Flow";
      case "reject-customization":
        return "Reject: Customization";
      case "reject-headers":
        return "Reject: Headers";
      case "security":
        return "Security Test";
      default:
        return category;
    }
  };

  const groupedScenarios = {
    success: scenarios.filter((s) => s.category === "success"),
    "reject-customization": scenarios.filter(
      (s) => s.category === "reject-customization"
    ),
    security: scenarios.filter((s) => s.category === "security"),
  };

  const passedCount = results.filter((r) => r.passed).length;
  const failedCount = results.filter((r) => !r.passed).length;
  const passRate =
    results.length > 0
      ? ((passedCount / results.length) * 100).toFixed(1)
      : "0";

  return (
    <div style={{ padding: "0 16px" }}>
      <div style={{ marginBottom: 24 }}>
        <Title level={2}>
          <ThunderboltOutlined /> Validation Flow Demo
        </Title>
        <Paragraph>
          Live demonstration of tenant and customization validation flows. Test
          scenarios match the PowerShell test suite for accurate validation.
        </Paragraph>
      </div>

      <Alert
        message="Demo Instructions"
        description="This demo validates tenant and customization IDs against middleware rules. Green tests pass validation, orange/purple tests are properly rejected. Note: 404 with ROUTE_NOT_FOUND means validation passed but route config is missing."
        type="info"
        showIcon
        style={{ marginBottom: 24 }}
        closable
      />

      {/* Control Panel */}
      <Card
        title="Control Panel"
        extra={
          <Space>
            <Button
              type="primary"
              size="large"
              icon={<PlayCircleOutlined />}
              onClick={runAllTests}
              loading={loading && currentTest === "all"}
            >
              Run All Tests
            </Button>
            <Button
              icon={<ReloadOutlined />}
              onClick={clearResults}
              disabled={results.length === 0}
            >
              Clear Results
            </Button>
          </Space>
        }
        style={{ marginBottom: 24 }}
      >
        <Row gutter={[16, 16]}>
          {/* Success Flows */}
          <Col xs={24} sm={24} md={8}>
            <Card
              type="inner"
              title={
                <Text strong style={{ color: "#52c41a" }}>
                  ✅ Success Flows
                </Text>
              }
              size="small"
            >
              <Space
                direction="vertical"
                style={{ width: "100%" }}
                size="small"
              >
                {groupedScenarios.success.map((scenario) => (
                  <Button
                    key={scenario.id}
                    block
                    icon={<ApiOutlined />}
                    onClick={() => runSingleTest(scenario)}
                    loading={loading && currentTest === scenario.id}
                    style={{
                      textAlign: "left",
                      height: "auto",
                      padding: "8px 12px",
                    }}
                  >
                    <div style={{ whiteSpace: "normal", textAlign: "left" }}>
                      {scenario.name}
                    </div>
                  </Button>
                ))}
              </Space>
            </Card>
          </Col>

          {/* Reject: Customization */}
          <Col xs={24} sm={24} md={8}>
            <Card
              type="inner"
              title={
                <Text strong style={{ color: "#fa8c16" }}>
                  🚫 Reject: Customization
                </Text>
              }
              size="small"
            >
              <Space
                direction="vertical"
                style={{ width: "100%" }}
                size="small"
              >
                {groupedScenarios["reject-customization"].map((scenario) => (
                  <Button
                    key={scenario.id}
                    block
                    icon={<ApiOutlined />}
                    onClick={() => runSingleTest(scenario)}
                    loading={loading && currentTest === scenario.id}
                    style={{
                      textAlign: "left",
                      height: "auto",
                      padding: "8px 12px",
                    }}
                  >
                    <div style={{ whiteSpace: "normal", textAlign: "left" }}>
                      {scenario.name}
                    </div>
                  </Button>
                ))}
              </Space>
            </Card>
          </Col>

          {/* Security Tests */}
          <Col xs={24} sm={24} md={8}>
            <Card
              type="inner"
              title={
                <Text strong style={{ color: "#722ed1" }}>
                  🔒 Security Tests
                </Text>
              }
              size="small"
            >
              <Space
                direction="vertical"
                style={{ width: "100%" }}
                size="small"
              >
                {groupedScenarios.security.map((scenario) => (
                  <Button
                    key={scenario.id}
                    block
                    icon={<ApiOutlined />}
                    onClick={() => runSingleTest(scenario)}
                    loading={loading && currentTest === scenario.id}
                    style={{
                      textAlign: "left",
                      height: "auto",
                      padding: "8px 12px",
                    }}
                  >
                    <div style={{ whiteSpace: "normal", textAlign: "left" }}>
                      {scenario.name}
                    </div>
                  </Button>
                ))}
              </Space>
            </Card>
          </Col>
        </Row>
      </Card>

      {/* Results Summary */}
      {results.length > 0 && (
        <Card
          title="Test Results Summary"
          style={{ marginBottom: 24 }}
          extra={
            <Space>
              <Badge count={passedCount} style={{ backgroundColor: "#52c41a" }}>
                <Tag color="green">Passed</Tag>
              </Badge>
              <Badge count={failedCount} style={{ backgroundColor: "#ff4d4f" }}>
                <Tag color="red">Failed</Tag>
              </Badge>
              <Text strong>Pass Rate: {passRate}%</Text>
            </Space>
          }
        >
          <Row gutter={16}>
            <Col xs={12} sm={12} md={6}>
              <Card bordered={false} style={{ background: "#f0f5ff" }}>
                <div style={{ textAlign: "center" }}>
                  <Title level={2} style={{ margin: 0, color: "#1890ff" }}>
                    {results.length}
                  </Title>
                  <Text>Total Tests</Text>
                </div>
              </Card>
            </Col>
            <Col xs={12} sm={12} md={6}>
              <Card bordered={false} style={{ background: "#f6ffed" }}>
                <div style={{ textAlign: "center" }}>
                  <Title level={2} style={{ margin: 0, color: "#52c41a" }}>
                    {passedCount}
                  </Title>
                  <Text>Passed</Text>
                </div>
              </Card>
            </Col>
            <Col xs={12} sm={12} md={6}>
              <Card bordered={false} style={{ background: "#fff1f0" }}>
                <div style={{ textAlign: "center" }}>
                  <Title level={2} style={{ margin: 0, color: "#ff4d4f" }}>
                    {failedCount}
                  </Title>
                  <Text>Failed</Text>
                </div>
              </Card>
            </Col>
            <Col xs={12} sm={12} md={6}>
              <Card bordered={false} style={{ background: "#fafafa" }}>
                <div style={{ textAlign: "center" }}>
                  <Title level={2} style={{ margin: 0, color: "#8c8c8c" }}>
                    {passRate}%
                  </Title>
                  <Text>Pass Rate</Text>
                </div>
              </Card>
            </Col>
          </Row>
        </Card>
      )}

      {/* Detailed Results Timeline */}
      {results.length > 0 && (
        <Card title="Detailed Request/Response Logs">
          <Timeline mode="left">
            {results.map((result, index) => (
              <Timeline.Item
                key={index}
                dot={
                  result.passed ? (
                    <CheckCircleOutlined
                      style={{ fontSize: 16, color: "#52c41a" }}
                    />
                  ) : (
                    <CloseCircleOutlined
                      style={{ fontSize: 16, color: "#ff4d4f" }}
                    />
                  )
                }
                color={result.passed ? "green" : "red"}
              >
                <Card
                  size="small"
                  style={{
                    border: `2px solid ${
                      result.passed ? "#52c41a" : "#ff4d4f"
                    }`,
                  }}
                >
                  <Row gutter={[16, 8]}>
                    <Col span={24}>
                      <Space>
                        <Text strong>{result.scenario.name}</Text>
                        <Tag color={getCategoryColor(result.scenario.category)}>
                          {getCategoryLabel(result.scenario.category)}
                        </Tag>
                        {result.passed ? (
                          <Tag color="success" icon={<CheckCircleOutlined />}>
                            PASSED
                          </Tag>
                        ) : (
                          <Tag color="error" icon={<CloseCircleOutlined />}>
                            FAILED
                          </Tag>
                        )}
                        <Text type="secondary">
                          {result.duration}ms |{" "}
                          {new Date(result.timestamp).toLocaleTimeString()}
                        </Text>
                      </Space>
                    </Col>
                    <Col span={24}>
                      <Text type="secondary">
                        {result.scenario.description}
                      </Text>
                    </Col>
                    <Col span={24}>
                      <Collapse ghost>
                        <Panel header="Request Details" key="1">
                          <pre style={{ background: "#f5f5f5", padding: 12 }}>
                            {`GET ${result.scenario.endpoint}
Headers:
  X-Tenant-ID: ${result.scenario.tenantId}${
                              result.scenario.customizationId
                                ? `\n  X-Customization-ID: ${result.scenario.customizationId}`
                                : ""
                            }

Expected:
  Status: ${result.scenario.expectedStatus}${
                              result.scenario.expectedCode
                                ? `\n  Code: ${result.scenario.expectedCode}`
                                : ""
                            }`}
                          </pre>
                        </Panel>
                        <Panel header="Response Details" key="2">
                          <pre style={{ background: "#f5f5f5", padding: 12 }}>
                            {`Status: ${result.status}
Code: ${result.responseCode || "N/A"}

Response Body:
${JSON.stringify(result.responseBody, null, 2)}`}
                          </pre>
                        </Panel>
                      </Collapse>
                    </Col>
                  </Row>
                </Card>
              </Timeline.Item>
            ))}
          </Timeline>
        </Card>
      )}

      {/* Database Configuration Reference */}
      <Card title="Test Data Configuration" style={{ marginTop: 24 }}>
        <Row gutter={16}>
          <Col xs={24} sm={24} md={12}>
            <Card type="inner" title="Tenants" size="small">
              <pre
                style={{
                  background: "#f5f5f5",
                  padding: 12,
                  fontSize: 12,
                  overflow: "auto",
                }}
              >
                {`┌────────────────┬────────────────────┐
│ tenant_id      │ has_customizations │
├────────────────┼────────────────────┤
│ default-tenant │ false              │
│ custom-tenant  │ true               │
└────────────────┴────────────────────┘`}
              </pre>
            </Card>
          </Col>
          <Col xs={24} sm={24} md={12}>
            <Card type="inner" title="Customizations" size="small">
              <pre
                style={{
                  background: "#f5f5f5",
                  padding: 12,
                  fontSize: 12,
                  overflow: "auto",
                }}
              >
                {`┌───────────────┬──────────────────┬──────────┐
│ tenant_id     │ customization_id │ status   │
├───────────────┼──────────────────┼──────────┤
│ custom-tenant │ CUST-001         │ Approved │
│ custom-tenant │ CUST-002         │ Approved │
│ custom-tenant │ CUST-003         │ Approved │
└───────────────┴──────────────────┴──────────┘`}
              </pre>
            </Card>
          </Col>
        </Row>
      </Card>
    </div>
  );
};

export default ValidationFlowDemo;
