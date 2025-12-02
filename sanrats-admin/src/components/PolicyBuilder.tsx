import React, { useState } from "react";
import {
  Form,
  Select,
  Input,
  Button,
  Card,
  Space,
  Checkbox,
  message,
} from "antd";
import { policyAPI, PolicyBuilderFormData } from "../services/policyAPI";

const { Option } = Select;
const { TextArea } = Input;

const PolicyBuilder: React.FC = () => {
  const [form] = Form.useForm();
  const [policyType, setPolicyType] = useState<string>("tenant_extension");
  const [loading, setLoading] = useState(false);
  const [generatedRego, setGeneratedRego] = useState<string>("");

  const handleSubmit = async (values: PolicyBuilderFormData) => {
    setLoading(true);
    try {
      const policy = await policyAPI.createFromBuilder(values);
      message.success(`Policy "${policy.name}" created successfully!`);
      setGeneratedRego(policy.rego_content);
      form.resetFields();
    } catch (error: any) {
      message.error(error.response?.data?.message || "Failed to create policy");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div style={{ padding: "24px" }}>
      <Card
        title="Policy Builder - No Code"
        style={{ maxWidth: 800, margin: "0 auto" }}
      >
        <Form
          form={form}
          layout="vertical"
          onFinish={handleSubmit}
          initialValues={{ policyType: "tenant_extension" }}
        >
          <Form.Item
            label="Policy Type"
            name="policyType"
            rules={[{ required: true, message: "Select a policy type" }]}
          >
            <Select onChange={(value) => setPolicyType(value)}>
              <Option value="tenant_extension">Tenant Extensions</Option>
              <Option value="tenant_route">Route Access</Option>
              <Option value="breaking_change">Breaking Change Rules</Option>
            </Select>
          </Form.Item>

          {policyType === "tenant_extension" && (
            <>
              <Form.Item
                label="Tenant Tier"
                name="tenantTier"
                rules={[{ required: true, message: "Select a tier" }]}
              >
                <Select placeholder="Select tenant tier">
                  <Option value="free">Free</Option>
                  <Option value="basic">Basic</Option>
                  <Option value="pro">Pro</Option>
                  <Option value="enterprise">Enterprise</Option>
                </Select>
              </Form.Item>

              <Form.Item label="Allowed Extensions" name="extensions">
                <Checkbox.Group>
                  <Space direction="vertical">
                    <Checkbox value="circuit_breaker">Circuit Breaker</Checkbox>
                    <Checkbox value="rate_limiting">Rate Limiting</Checkbox>
                    <Checkbox value="load_balancing">Load Balancing</Checkbox>
                    <Checkbox value="caching">Caching</Checkbox>
                    <Checkbox value="compression">Compression</Checkbox>
                    <Checkbox value="authentication">Authentication</Checkbox>
                    <Checkbox value="cors">CORS</Checkbox>
                    <Checkbox value="monitoring">Monitoring</Checkbox>
                  </Space>
                </Checkbox.Group>
              </Form.Item>
            </>
          )}

          {policyType === "tenant_route" && (
            <>
              <Form.Item
                label="Route Category"
                name="routeCategory"
                rules={[{ required: true, message: "Select a category" }]}
              >
                <Select placeholder="Select route category">
                  <Option value="public">Public (No authentication)</Option>
                  <Option value="authenticated">Authenticated Users</Option>
                  <Option value="premium">Premium Features</Option>
                  <Option value="admin">Admin Only</Option>
                </Select>
              </Form.Item>

              <Form.Item
                label="Path Pattern"
                name="pathPattern"
                rules={[{ required: true, message: "Enter a path pattern" }]}
                extra="Examples: /api/users, /api/v1/*, /admin/*"
              >
                <Input placeholder="/api/example/*" />
              </Form.Item>
            </>
          )}

          {policyType === "breaking_change" && (
            <>
              <Form.Item
                label="Rule Type"
                name="ruleType"
                rules={[{ required: true, message: "Select a rule type" }]}
              >
                <Select placeholder="Select rule type">
                  <Option value="ENDPOINT">Endpoint Changes</Option>
                  <Option value="FIELD">Field Changes</Option>
                  <Option value="TYPE_CHANGE">Type Changes</Option>
                  <Option value="AUTHENTICATION">Authentication Changes</Option>
                  <Option value="RATE_LIMIT">Rate Limit Changes</Option>
                </Select>
              </Form.Item>

              <Form.Item
                label="Severity"
                name="severity"
                rules={[{ required: true, message: "Select severity" }]}
              >
                <Select placeholder="Select severity">
                  <Option value="CRITICAL">Critical (Blocks Deployment)</Option>
                  <Option value="HIGH">High (Requires Approval)</Option>
                  <Option value="MEDIUM">Medium (Warning)</Option>
                  <Option value="LOW">Low (Info)</Option>
                </Select>
              </Form.Item>
            </>
          )}

          <Form.Item
            label="Description"
            name="description"
            rules={[{ required: true, message: "Provide a description" }]}
          >
            <TextArea
              rows={3}
              placeholder="Describe what this policy does..."
            />
          </Form.Item>

          <Form.Item>
            <Space>
              <Button type="primary" htmlType="submit" loading={loading}>
                Create Policy
              </Button>
              <Button onClick={() => form.resetFields()}>Reset</Button>
            </Space>
          </Form.Item>
        </Form>

        {generatedRego && (
          <Card title="Generated Rego (Preview Only)" style={{ marginTop: 16 }}>
            <pre
              style={{
                background: "#f5f5f5",
                padding: 16,
                borderRadius: 4,
                overflow: "auto",
              }}
            >
              {generatedRego}
            </pre>
          </Card>
        )}
      </Card>
    </div>
  );
};

export default PolicyBuilder;
