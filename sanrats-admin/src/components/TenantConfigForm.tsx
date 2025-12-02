import React, { useState } from "react";
import {
  Form,
  Input,
  Select,
  Switch,
  InputNumber,
  Button,
  Card,
  Space,
  Checkbox,
  Divider,
  Row,
  Col,
  Tag,
  message,
} from "antd";
import { PlusOutlined, DeleteOutlined } from "@ant-design/icons";

const { Option } = Select;
const { TextArea } = Input;

interface TenantConfigFormProps {
  tenantId?: string;
  initialValues?: any;
  onSubmit: (values: any) => Promise<void>;
  onCancel?: () => void;
}

const TenantConfigForm: React.FC<TenantConfigFormProps> = ({
  tenantId,
  initialValues,
  onSubmit,
  onCancel,
}) => {
  const [form] = Form.useForm();
  const [loading, setLoading] = useState(false);
  const [routePolicies, setRoutePolicies] = useState<any[]>([]);

  // Load initial values into form when editing
  React.useEffect(() => {
    if (initialValues) {
      form.setFieldsValue(initialValues);
    }
  }, [initialValues, form]);

  const extensionOptions = [
    { label: "Circuit Breaker", value: "circuit_breaker" },
    { label: "Rate Limiting", value: "rate_limiting" },
    { label: "Load Balancing", value: "load_balancing" },
    { label: "Caching", value: "caching" },
    { label: "Authentication", value: "authentication" },
    { label: "CORS", value: "cors" },
    { label: "Monitoring", value: "monitoring" },
    { label: "Compression", value: "compression" },
  ];

  const handleSubmit = async (values: any) => {
    setLoading(true);
    try {
      await onSubmit({
        ...values,
        route_policies: routePolicies,
      });
      message.success("Tenant configuration saved successfully");
      form.resetFields();
    } catch (error) {
      message.error("Failed to save tenant configuration");
    } finally {
      setLoading(false);
    }
  };

  const addRoutePolicy = () => {
    setRoutePolicies([
      ...routePolicies,
      {
        route_pattern: "",
        method: "GET",
        allowed: true,
        require_auth: true,
        allowed_roles: [],
      },
    ]);
  };

  const removeRoutePolicy = (index: number) => {
    const newPolicies = [...routePolicies];
    newPolicies.splice(index, 1);
    setRoutePolicies(newPolicies);
  };

  const updateRoutePolicy = (index: number, field: string, value: any) => {
    const newPolicies = [...routePolicies];
    newPolicies[index][field] = value;
    setRoutePolicies(newPolicies);
  };

  return (
    <Form
      form={form}
      layout="vertical"
      onFinish={handleSubmit}
      initialValues={
        initialValues || {
          tier: "free",
          status: "active",
          rate_limit_per_minute: 60,
          rate_limit_per_hour: 1000,
          burst_limit: 10,
          circuit_breaker_threshold: 5,
          circuit_breaker_timeout: 30,
          cache_ttl: 300,
        }
      }
    >
      <Card title="Basic Information">
        <Row gutter={16}>
          <Col span={12}>
            <Form.Item
              label="Tenant ID"
              name="tenant_id"
              rules={[{ required: true, message: "Please enter tenant ID" }]}
            >
              <Input placeholder="tenant-001" disabled={!!tenantId} />
            </Form.Item>
          </Col>
          <Col span={12}>
            <Form.Item
              label="Tenant Name"
              name="tenant_name"
              rules={[{ required: true, message: "Please enter tenant name" }]}
            >
              <Input placeholder="Acme Corporation" />
            </Form.Item>
          </Col>
        </Row>

        <Row gutter={16}>
          <Col span={12}>
            <Form.Item
              label="Subscription Tier"
              name="tier"
              rules={[{ required: true }]}
            >
              <Select>
                <Option value="free">Free</Option>
                <Option value="basic">Basic</Option>
                <Option value="pro">Pro</Option>
                <Option value="enterprise">Enterprise</Option>
              </Select>
            </Form.Item>
          </Col>
          <Col span={12}>
            <Form.Item
              label="Status"
              name="status"
              rules={[{ required: true }]}
            >
              <Select>
                <Option value="active">Active</Option>
                <Option value="suspended">Suspended</Option>
                <Option value="inactive">Inactive</Option>
              </Select>
            </Form.Item>
          </Col>
        </Row>
      </Card>

      <Card title="Service Customizations" style={{ marginTop: 16 }}>
        <Form.Item
          label="Enabled Extensions"
          name="enabled_extensions"
          tooltip="Select which middleware features this tenant can use"
        >
          <Checkbox.Group options={extensionOptions} />
        </Form.Item>

        <Form.Item
          label="Custom Configuration (JSON)"
          name="customization_config"
          tooltip="Advanced JSON configuration for customizations"
        >
          <TextArea
            rows={4}
            placeholder='{"custom_header": "value", "timeout": 5000}'
          />
        </Form.Item>
      </Card>

      <Card title="Rate Limiting" style={{ marginTop: 16 }}>
        <Row gutter={16}>
          <Col span={8}>
            <Form.Item label="Requests per Minute" name="rate_limit_per_minute">
              <InputNumber min={1} style={{ width: "100%" }} />
            </Form.Item>
          </Col>
          <Col span={8}>
            <Form.Item label="Requests per Hour" name="rate_limit_per_hour">
              <InputNumber min={1} style={{ width: "100%" }} />
            </Form.Item>
          </Col>
          <Col span={8}>
            <Form.Item
              label="Burst Limit"
              name="burst_limit"
              tooltip="Maximum requests allowed in a burst"
            >
              <InputNumber min={1} style={{ width: "100%" }} />
            </Form.Item>
          </Col>
        </Row>
      </Card>

      <Card title="Circuit Breaker" style={{ marginTop: 16 }}>
        <Form.Item
          label="Enable Circuit Breaker"
          name="circuit_breaker_enabled"
          valuePropName="checked"
        >
          <Switch />
        </Form.Item>

        <Row gutter={16}>
          <Col span={12}>
            <Form.Item
              label="Failure Threshold"
              name="circuit_breaker_threshold"
              tooltip="Number of failures before circuit opens"
            >
              <InputNumber min={1} style={{ width: "100%" }} />
            </Form.Item>
          </Col>
          <Col span={12}>
            <Form.Item
              label="Timeout (seconds)"
              name="circuit_breaker_timeout"
              tooltip="How long to wait before trying again"
            >
              <InputNumber min={1} style={{ width: "100%" }} />
            </Form.Item>
          </Col>
        </Row>
      </Card>

      <Card title="Caching" style={{ marginTop: 16 }}>
        <Form.Item
          label="Enable Caching"
          name="cache_enabled"
          valuePropName="checked"
        >
          <Switch />
        </Form.Item>

        <Form.Item label="Cache TTL (seconds)" name="cache_ttl">
          <InputNumber min={1} style={{ width: "100%" }} />
        </Form.Item>
      </Card>

      <Card
        title="Route Policies"
        style={{ marginTop: 16 }}
        extra={
          <Button
            type="dashed"
            icon={<PlusOutlined />}
            onClick={addRoutePolicy}
          >
            Add Route Policy
          </Button>
        }
      >
        {routePolicies.length === 0 ? (
          <div style={{ textAlign: "center", padding: "20px", color: "#999" }}>
            No route policies configured. Click "Add Route Policy" to start.
          </div>
        ) : (
          <Space direction="vertical" style={{ width: "100%" }} size="middle">
            {routePolicies.map((policy, index) => (
              <Card
                key={index}
                size="small"
                extra={
                  <Button
                    danger
                    type="text"
                    icon={<DeleteOutlined />}
                    onClick={() => removeRoutePolicy(index)}
                  />
                }
              >
                <Row gutter={16}>
                  <Col span={12}>
                    <label>Route Pattern</label>
                    <Input
                      placeholder="/api/users/*"
                      value={policy.route_pattern}
                      onChange={(e) =>
                        updateRoutePolicy(
                          index,
                          "route_pattern",
                          e.target.value
                        )
                      }
                    />
                  </Col>
                  <Col span={6}>
                    <label>Method</label>
                    <Select
                      value={policy.method}
                      onChange={(value) =>
                        updateRoutePolicy(index, "method", value)
                      }
                      style={{ width: "100%" }}
                    >
                      <Option value="*">All Methods</Option>
                      <Option value="GET">GET</Option>
                      <Option value="POST">POST</Option>
                      <Option value="PUT">PUT</Option>
                      <Option value="DELETE">DELETE</Option>
                      <Option value="PATCH">PATCH</Option>
                    </Select>
                  </Col>
                  <Col span={6}>
                    <label>Allowed</label>
                    <Switch
                      checked={policy.allowed}
                      onChange={(checked) =>
                        updateRoutePolicy(index, "allowed", checked)
                      }
                      checkedChildren="Yes"
                      unCheckedChildren="No"
                    />
                  </Col>
                </Row>
                <Row gutter={16} style={{ marginTop: 12 }}>
                  <Col span={12}>
                    <label>Require Authentication</label>
                    <Switch
                      checked={policy.require_auth}
                      onChange={(checked) =>
                        updateRoutePolicy(index, "require_auth", checked)
                      }
                    />
                  </Col>
                  <Col span={12}>
                    <label>Custom Rate Limit (optional)</label>
                    <InputNumber
                      placeholder="Override default"
                      value={policy.custom_rate_limit}
                      onChange={(value) =>
                        updateRoutePolicy(index, "custom_rate_limit", value)
                      }
                      style={{ width: "100%" }}
                    />
                  </Col>
                </Row>
              </Card>
            ))}
          </Space>
        )}
      </Card>

      <Divider />

      <Space>
        <Button type="primary" htmlType="submit" loading={loading} size="large">
          {tenantId ? "Update Configuration" : "Create Configuration"}
        </Button>
        {onCancel && (
          <Button onClick={onCancel} size="large">
            Cancel
          </Button>
        )}
      </Space>
    </Form>
  );
};

export default TenantConfigForm;
