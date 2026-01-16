import React, { useState, useEffect } from "react";
import { useNavigate } from "react-router-dom";
import {
  Form,
  Input,
  Button,
  Card,
  Typography,
  message,
  Select,
  Space,
  Row,
  Col,
  Divider,
} from "antd";
import { ArrowLeftOutlined, SaveOutlined } from "@ant-design/icons";
import customizationAPI, {
  CreateCustomizationRequest,
} from "../api/customizationAPI";
import { tenantConfigAPI } from "../services/tenantConfigAPI";

const { Title, Text } = Typography;
const { TextArea } = Input;
const { Option } = Select;

const CustomizationCreatePage: React.FC = () => {
  const navigate = useNavigate();
  const [form] = Form.useForm();
  const [loading, setLoading] = useState(false);
  const [tenants, setTenants] = useState<any[]>([]);
  const [configJson, setConfigJson] = useState("{}");

  useEffect(() => {
    fetchTenants();
    // Set default config
    setConfigJson(JSON.stringify({ example_key: "example_value" }, null, 2));
  }, []);

  const fetchTenants = async () => {
    try {
      const data = await tenantConfigAPI.list();
      console.log("Fetched tenants:", data);
      setTenants(data || []);
    } catch (error: any) {
      console.error("Error fetching tenants:", error);
      message.error(
        "Failed to fetch tenants: " +
          (error.response?.data?.message || error.message)
      );
    }
  };

  const handleSubmit = async (values: any) => {
    setLoading(true);
    try {
      // Parse JSON config
      let configObj;
      try {
        configObj = JSON.parse(configJson);
      } catch (e) {
        message.error("Invalid JSON in configuration");
        setLoading(false);
        return;
      }

      const requestData: CreateCustomizationRequest = {
        customization_id: values.customization_id,
        tenant_id: values.tenant_id,
        name: values.name,
        description: values.description,
        type: values.type,
        status: values.status || "Pending",
        config: configObj,
        version: values.version || "1.0.0",
      };

      await customizationAPI.createCustomization(requestData);
      message.success("Customization created successfully");
      navigate("/customizations");
    } catch (error: any) {
      message.error(
        error.response?.data?.message || "Failed to create customization"
      );
    } finally {
      setLoading(false);
    }
  };

  const handleCancel = () => {
    navigate("/customizations");
  };

  const loadExampleConfig = (type: string) => {
    const examples: Record<string, any> = {
      Feature: {
        enabled: true,
        feature_flags: {
          advanced_search: true,
          bulk_operations: true,
        },
        limits: {
          max_items: 1000,
          rate_limit: 100,
        },
      },
      "Business Logic": {
        rules: [
          {
            condition: "amount > 1000",
            action: "require_approval",
          },
          {
            condition: "priority == 'high'",
            action: "escalate_to_manager",
          },
        ],
        thresholds: {
          warning: 0.75,
          critical: 0.9,
        },
      },
      Integration: {
        webhook_url: "https://example.com/webhook",
        retry_attempts: 3,
        timeout_ms: 5000,
        headers: {
          "X-API-Key": "your-api-key",
        },
      },
      Workflow: {
        steps: [
          { name: "validate", timeout: 1000 },
          { name: "process", timeout: 5000 },
          { name: "notify", timeout: 2000 },
        ],
        on_failure: "rollback",
        max_retries: 3,
      },
      Security: {
        encryption_required: true,
        allowed_ips: ["10.0.0.0/8", "192.168.0.0/16"],
        mfa_required: false,
        session_timeout_minutes: 30,
      },
    };

    if (examples[type]) {
      setConfigJson(JSON.stringify(examples[type], null, 2));
    }
  };

  return (
    <div>
      <div style={{ marginBottom: 24 }}>
        <Button
          icon={<ArrowLeftOutlined />}
          onClick={handleCancel}
          style={{ marginBottom: 16 }}
        >
          Back to Customizations
        </Button>
        <Title level={2} style={{ margin: 0 }}>
          Create New Customization
        </Title>
        <Text type="secondary">Define a new customization for a tenant</Text>
      </div>

      <Card>
        <Form
          form={form}
          layout="vertical"
          onFinish={handleSubmit}
          initialValues={{
            status: "Pending",
            version: "1.0.0",
            type: "Feature",
          }}
        >
          <Row gutter={16}>
            <Col span={12}>
              <Form.Item
                label="Customization ID"
                name="customization_id"
                rules={[
                  {
                    required: true,
                    message: "Please enter customization ID",
                  },
                  {
                    pattern: /^[A-Z]+-\d+$/,
                    message: 'Format must be like "RETAIL-001" or "HEALTH-001"',
                  },
                ]}
                extra="Format: TENANT-###  (e.g., RETAIL-001, HEALTH-001)"
              >
                <Input
                  placeholder="e.g., RETAIL-001"
                  style={{ fontFamily: "monospace" }}
                />
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item
                label="Tenant"
                name="tenant_id"
                rules={[{ required: true, message: "Please select tenant" }]}
              >
                <Select
                  placeholder="Select tenant"
                  showSearch
                  filterOption={(input, option) => {
                    const label = option?.label || option?.children;
                    const searchText = String(label || "").toLowerCase();
                    return searchText.includes(input.toLowerCase());
                  }}
                >
                  {tenants.map((tenant) => (
                    <Option key={tenant.tenant_id} value={tenant.tenant_id}>
                      {tenant.tenant_name} ({tenant.tenant_id})
                    </Option>
                  ))}
                </Select>
              </Form.Item>
            </Col>
          </Row>

          <Form.Item
            label="Name"
            name="name"
            rules={[
              { required: true, message: "Please enter customization name" },
            ]}
          >
            <Input placeholder="e.g., Inventory Real-Time Sync" />
          </Form.Item>

          <Form.Item
            label="Description"
            name="description"
            rules={[{ required: true, message: "Please enter description" }]}
          >
            <TextArea
              rows={3}
              placeholder="Describe what this customization does..."
            />
          </Form.Item>

          <Row gutter={16}>
            <Col span={8}>
              <Form.Item
                label="Type"
                name="type"
                rules={[{ required: true, message: "Please select type" }]}
              >
                <Select
                  placeholder="Select type"
                  onChange={(value) => loadExampleConfig(value)}
                >
                  <Option value="Feature">Feature</Option>
                  <Option value="Business Logic">Business Logic</Option>
                  <Option value="Integration">Integration</Option>
                  <Option value="Workflow">Workflow</Option>
                  <Option value="Security">Security</Option>
                </Select>
              </Form.Item>
            </Col>
            <Col span={8}>
              <Form.Item
                label="Status"
                name="status"
                rules={[{ required: true, message: "Please select status" }]}
              >
                <Select placeholder="Select status">
                  <Option value="Pending">Pending (Requires Approval)</Option>
                  <Option value="Approved">Approved</Option>
                  <Option value="Disabled">Disabled</Option>
                </Select>
              </Form.Item>
            </Col>
            <Col span={8}>
              <Form.Item
                label="Version"
                name="version"
                rules={[{ required: true, message: "Please enter version" }]}
              >
                <Input
                  placeholder="e.g., 1.0.0"
                  style={{ fontFamily: "monospace" }}
                />
              </Form.Item>
            </Col>
          </Row>

          <Divider />

          <Form.Item
            label={
              <Space>
                <span>Configuration (JSON)</span>
                <Text type="secondary" style={{ fontSize: "12px" }}>
                  - Must be valid JSON
                </Text>
              </Space>
            }
          >
            <TextArea
              rows={12}
              value={configJson}
              onChange={(e) => setConfigJson(e.target.value)}
              placeholder='{"key": "value"}'
              style={{
                fontFamily: "monospace",
                fontSize: "13px",
              }}
            />
            <div style={{ marginTop: 8 }}>
              <Text type="secondary" style={{ fontSize: "12px" }}>
                💡 Tip: Select a Type above to load an example configuration
              </Text>
            </div>
          </Form.Item>

          <Form.Item style={{ marginTop: 24, marginBottom: 0 }}>
            <Space>
              <Button
                type="primary"
                htmlType="submit"
                size="large"
                icon={<SaveOutlined />}
                loading={loading}
              >
                Create Customization
              </Button>
              <Button size="large" onClick={handleCancel}>
                Cancel
              </Button>
            </Space>
          </Form.Item>
        </Form>
      </Card>
    </div>
  );
};

export default CustomizationCreatePage;
