import React, { useState, useEffect } from "react";
import {
  Form,
  Input,
  Select,
  Button,
  Card,
  Space,
  message,
  Row,
  Col,
  Tag,
  Divider,
  Typography,
} from "antd";
import { MinusCircleOutlined, PlusOutlined } from "@ant-design/icons";
import { useNavigate, useParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  policyTemplateAPI,
  CreateTemplateRequest,
} from "../services/policyTemplateAPI";
import { ALL_POLICY_TEMPLATES } from "../data/policyTemplates";

const { TextArea } = Input;
const { Option } = Select;
const { Title, Text } = Typography;

export default function PolicyTemplateFormPage() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [form] = Form.useForm();
  const [selectedPredefined, setSelectedPredefined] = useState<string | null>(
    null
  );

  const isEditMode = !!id;

  // Load existing template for edit
  const { data: existingTemplate } = useQuery({
    queryKey: ["policy-template", id],
    queryFn: () => policyTemplateAPI.getById(id!),
    enabled: isEditMode,
  });

  useEffect(() => {
    if (existingTemplate) {
      // Convert JSON objects to strings for form fields
      const formatJsonField = (field: any) => {
        if (!field) return "";
        if (typeof field === "string") return field;
        try {
          return JSON.stringify(field, null, 2);
        } catch (e) {
          return String(field);
        }
      };

      form.setFieldsValue({
        name: existingTemplate.name,
        version: existingTemplate.version,
        category: existingTemplate.category,
        policy_scope: existingTemplate.policy_scope || "TENANT",
        description: existingTemplate.description,
        template_content: existingTemplate.template_content,
        parameter_schema: formatJsonField(existingTemplate.parameter_schema),
        example_parameters: formatJsonField(
          existingTemplate.example_parameters
        ),
        tags: existingTemplate.tags || [],
      });
    }
  }, [existingTemplate, form]);

  const createMutation = useMutation({
    mutationFn: (data: CreateTemplateRequest) => policyTemplateAPI.create(data),
    onSuccess: () => {
      message.success("Template created successfully");
      queryClient.invalidateQueries({ queryKey: ["policy-templates"] });
      navigate("/policy-templates");
    },
    onError: () => {
      message.error("Failed to create template");
    },
  });

  const updateMutation = useMutation({
    mutationFn: (data: any) => policyTemplateAPI.update(id!, data),
    onSuccess: () => {
      message.success("Template updated successfully");
      queryClient.invalidateQueries({ queryKey: ["policy-templates"] });
      navigate("/policy-templates");
    },
    onError: () => {
      message.error("Failed to update template");
    },
  });

  const handleSubmit = (values: any) => {
    // Parse JSON strings to objects
    let parameterSchema = {};
    let exampleParameters = {};

    try {
      if (
        values.parameter_schema &&
        typeof values.parameter_schema === "string"
      ) {
        parameterSchema = JSON.parse(values.parameter_schema);
      } else {
        parameterSchema = values.parameter_schema || {};
      }
    } catch (e) {
      message.error("Invalid Parameter Schema JSON");
      return;
    }

    try {
      if (
        values.example_parameters &&
        typeof values.example_parameters === "string"
      ) {
        exampleParameters = JSON.parse(values.example_parameters);
      } else {
        exampleParameters = values.example_parameters || {};
      }
    } catch (e) {
      message.error("Invalid Example Parameters JSON");
      return;
    }

    const templateData: CreateTemplateRequest = {
      name: values.name,
      category: values.category,
      description: values.description,
      template_content: values.template_content,
      parameter_schema: parameterSchema,
      example_parameters: exampleParameters,
      version: values.version || "v1.0.0",
      tags: values.tags || [],
    };

    if (isEditMode) {
      updateMutation.mutate(templateData);
    } else {
      createMutation.mutate(templateData);
    }
  };

  const loadPredefinedTemplate = (templateId: string) => {
    const template = ALL_POLICY_TEMPLATES.find((t) => t.id === templateId);
    if (template) {
      // Convert parameters array to schema format
      const parameterSchema = {
        required: template.parameters
          .filter((p) => p.required)
          .map((p) => p.name),
        properties: template.parameters.reduce((acc, param) => {
          acc[param.name] = {
            type: param.type,
            description: param.description,
            ...(param.options && { enum: param.options }),
            ...(param.default !== undefined && { default: param.default }),
          };
          return acc;
        }, {} as Record<string, any>),
      };

      form.setFieldsValue({
        name: template.name,
        category: template.category,
        description: template.description,
        template_content: template.templateContent,
        parameter_schema: JSON.stringify(parameterSchema, null, 2),
        example_parameters: JSON.stringify(template.exampleParameters, null, 2),
        tags: template.tags,
      });
      setSelectedPredefined(templateId);
      message.success("Predefined template loaded");
    }
  };

  return (
    <div>
      <Card
        title={
          <Title level={2} style={{ margin: 0 }}>
            {isEditMode ? "Edit Policy Template" : "Create Policy Template"}
          </Title>
        }
      >
        {!isEditMode && (
          <Card
            type="inner"
            title="Load Predefined Template"
            style={{ marginBottom: 24 }}
          >
            <Select
              style={{ width: "100%" }}
              placeholder="Select a predefined template to start from..."
              onChange={loadPredefinedTemplate}
              value={selectedPredefined}
              allowClear
            >
              {ALL_POLICY_TEMPLATES.map((template) => (
                <Option key={template.id} value={template.id}>
                  <Space>
                    <Tag
                      color={
                        template.category === "SECURITY"
                          ? "red"
                          : template.category === "ACCESS_CONTROL"
                          ? "orange"
                          : template.category === "FEATURE_MANAGEMENT"
                          ? "green"
                          : "purple"
                      }
                    >
                      {template.category.replace("_", " ")}
                    </Tag>
                    <strong>{template.name}</strong>
                    <Text type="secondary">- {template.description}</Text>
                  </Space>
                </Option>
              ))}
            </Select>
          </Card>
        )}

        <Form
          form={form}
          layout="vertical"
          onFinish={handleSubmit}
          initialValues={{
            version: "v1.0.0",
            tags: [],
          }}
        >
          <Row gutter={16}>
            <Col span={16}>
              <Form.Item
                label="Template Name"
                name="name"
                rules={[
                  { required: true, message: "Please enter template name" },
                ]}
              >
                <Input placeholder="e.g., Tier-Based Access Control" />
              </Form.Item>
            </Col>
            <Col span={8}>
              <Form.Item
                label="Version"
                name="version"
                rules={[{ required: true }]}
              >
                <Input placeholder="v1.0.0" />
              </Form.Item>
            </Col>
          </Row>

          <Row gutter={16}>
            <Col span={12}>
              <Form.Item
                label="Category"
                name="category"
                rules={[{ required: true, message: "Please select category" }]}
              >
                <Select placeholder="Select category">
                  <Option value="SECURITY">Security</Option>
                  <Option value="ACCESS_CONTROL">Access Control</Option>
                  <Option value="FEATURE_MANAGEMENT">Feature Management</Option>
                  <Option value="BREAKING_CHANGES">Breaking Changes</Option>
                </Select>
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item
                label="Policy Scope"
                name="policy_scope"
                initialValue="TENANT"
              >
                <Select>
                  <Option value="TENANT">Tenant (Default Policies)</Option>
                  <Option value="CUSTOMIZATION">Customization-Specific</Option>
                  <Option value="BOTH">Both</Option>
                </Select>
              </Form.Item>
            </Col>
          </Row>

          <Form.Item
            label="Description"
            name="description"
            rules={[{ required: true, message: "Please enter description" }]}
          >
            <TextArea
              rows={3}
              placeholder="Describe what this template does..."
            />
          </Form.Item>

          <Form.Item
            label={
              <Space>
                <span>Template Content (Rego)</span>
                <Text type="secondary">
                  Use placeholders like {"{{TENANT_ID}}"}, {"{{TIER}}"}
                </Text>
              </Space>
            }
            name="template_content"
            rules={[
              { required: true, message: "Please enter template content" },
            ]}
          >
            <TextArea
              rows={15}
              placeholder="package tenant.access&#10;&#10;allow {&#10;  input.tenant_id == {{TENANT_ID}}&#10;  input.tier == {{TIER}}&#10;}"
              style={{ fontFamily: "monospace" }}
            />
          </Form.Item>

          <Divider>Parameter Schema</Divider>

          <Form.Item
            label="Parameter Schema (JSON)"
            name="parameter_schema"
            tooltip="Define required and optional parameters for this template"
          >
            <TextArea
              rows={8}
              placeholder='{"required": ["TENANT_ID", "TIER"], "properties": {...}}'
              style={{ fontFamily: "monospace" }}
            />
          </Form.Item>

          <Form.Item
            label="Example Parameters (JSON)"
            name="example_parameters"
          >
            <TextArea
              rows={6}
              placeholder='{"TENANT_ID": "acme-corp", "TIER": "enterprise"}'
              style={{ fontFamily: "monospace" }}
            />
          </Form.Item>

          <Form.Item label="Tags" name="tags">
            <Select
              mode="tags"
              placeholder="Add tags for categorization..."
              style={{ width: "100%" }}
            />
          </Form.Item>

          <Form.Item>
            <Space>
              <Button
                type="primary"
                htmlType="submit"
                loading={createMutation.isPending || updateMutation.isPending}
              >
                {isEditMode ? "Update Template" : "Create Template"}
              </Button>
              <Button onClick={() => navigate("/policy-templates")}>
                Cancel
              </Button>
            </Space>
          </Form.Item>
        </Form>
      </Card>
    </div>
  );
}
