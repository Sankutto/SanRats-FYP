import React, { useState, useEffect } from "react";
import { useNavigate, useParams } from "react-router-dom";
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
  Spin,
} from "antd";
import { ArrowLeftOutlined, SaveOutlined } from "@ant-design/icons";
import customizationAPI, {
  Customization,
  UpdateCustomizationRequest,
} from "../api/customizationAPI";
import { tenantConfigAPI } from "../services/tenantConfigAPI";

const { Title, Text } = Typography;
const { TextArea } = Input;
const { Option } = Select;

const CustomizationEditPage: React.FC = () => {
  const navigate = useNavigate();
  const { customizationId } = useParams<{ customizationId: string }>();
  const [form] = Form.useForm();
  const [loading, setLoading] = useState(false);
  const [fetching, setFetching] = useState(true);
  const [tenants, setTenants] = useState<any[]>([]);
  const [configJson, setConfigJson] = useState("{}");
  const [customization, setCustomization] = useState<Customization | null>(
    null
  );

  useEffect(() => {
    fetchData();
  }, [customizationId]);

  const fetchData = async () => {
    setFetching(true);
    try {
      const [customizationData, tenantsData] = await Promise.all([
        customizationAPI.getCustomization(customizationId!),
        tenantConfigAPI.list(),
      ]);

      console.log("Fetched tenants:", tenantsData);
      setCustomization(customizationData);
      setTenants(tenantsData || []);

      // Set form values
      form.setFieldsValue({
        customization_id: customizationData.customization_id,
        tenant_id: customizationData.tenant_id,
        name: customizationData.name,
        description: customizationData.description,
        type: customizationData.type,
        status: customizationData.status,
        version: customizationData.version,
      });

      // Set config JSON
      setConfigJson(JSON.stringify(customizationData.config, null, 2));
    } catch (error: any) {
      message.error(
        error.response?.data?.message || "Failed to fetch customization"
      );
      navigate("/customizations");
    } finally {
      setFetching(false);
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

      const requestData: UpdateCustomizationRequest = {
        name: values.name,
        description: values.description,
        type: values.type,
        status: values.status,
        config: configObj,
        version: values.version,
      };

      await customizationAPI.updateCustomization(customizationId!, requestData);
      message.success("Customization updated successfully");
      navigate("/customizations");
    } catch (error: any) {
      message.error(
        error.response?.data?.message || "Failed to update customization"
      );
    } finally {
      setLoading(false);
    }
  };

  const handleCancel = () => {
    navigate("/customizations");
  };

  if (fetching) {
    return (
      <div style={{ textAlign: "center", padding: "100px 0" }}>
        <Spin size="large" />
        <div style={{ marginTop: 16 }}>
          <Text>Loading customization...</Text>
        </div>
      </div>
    );
  }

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
          Edit Customization
        </Title>
        <Text type="secondary">
          Update customization details and configuration
        </Text>
      </div>

      <Card>
        <Form form={form} layout="vertical" onFinish={handleSubmit}>
          <Row gutter={16}>
            <Col span={12}>
              <Form.Item label="Customization ID" name="customization_id">
                <Input
                  disabled
                  style={{
                    fontFamily: "monospace",
                    color: "#000",
                    fontWeight: 500,
                  }}
                />
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item label="Tenant" name="tenant_id">
                <Select disabled>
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
                <Select placeholder="Select type">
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
                  <Option value="Pending">Pending</Option>
                  <Option value="Approved">Approved</Option>
                  <Option value="Rejected">Rejected</Option>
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
          </Form.Item>

          {customization && (
            <Card
              size="small"
              style={{
                background: "#f5f5f5",
                marginBottom: 24,
                borderRadius: 8,
              }}
            >
              <Row gutter={16}>
                <Col span={8}>
                  <Text type="secondary">Created</Text>
                  <div>
                    <Text strong>
                      {new Date(customization.created_at!).toLocaleString()}
                    </Text>
                  </div>
                </Col>
                <Col span={8}>
                  <Text type="secondary">Last Updated</Text>
                  <div>
                    <Text strong>
                      {new Date(customization.updated_at!).toLocaleString()}
                    </Text>
                  </div>
                </Col>
                {customization.approved_at && (
                  <Col span={8}>
                    <Text type="secondary">Approved</Text>
                    <div>
                      <Text strong>
                        {new Date(customization.approved_at).toLocaleString()}
                      </Text>
                      {customization.approved_by && (
                        <div>
                          <Text type="secondary" style={{ fontSize: "12px" }}>
                            by {customization.approved_by}
                          </Text>
                        </div>
                      )}
                    </div>
                  </Col>
                )}
              </Row>
            </Card>
          )}

          <Form.Item style={{ marginTop: 24, marginBottom: 0 }}>
            <Space>
              <Button
                type="primary"
                htmlType="submit"
                size="large"
                icon={<SaveOutlined />}
                loading={loading}
              >
                Update Customization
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

export default CustomizationEditPage;
