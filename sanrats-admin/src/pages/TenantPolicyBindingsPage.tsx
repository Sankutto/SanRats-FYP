import React, { useState } from "react";
import {
  Table,
  Button,
  Tag,
  Space,
  Card,
  Select,
  Input,
  Modal,
  Form,
  message,
  Popconfirm,
  Badge,
  Tooltip,
  Tabs,
} from "antd";
import {
  PlusOutlined,
  PlayCircleOutlined,
  DeleteOutlined,
  ReloadOutlined,
  SettingOutlined,
} from "@ant-design/icons";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  tenantPolicyBindingAPI,
  policyTemplateAPI,
  TenantPolicyBinding,
  PolicyTemplate,
} from "../services/policyTemplateAPI";

const { Search } = Input;
const { Option } = Select;
const { TextArea } = Input;

export default function TenantPolicyBindingsPage() {
  const queryClient = useQueryClient();
  const [selectedTenant, setSelectedTenant] = useState<string | null>(null);
  const [isModalVisible, setIsModalVisible] = useState(false);
  const [editingBinding, setEditingBinding] =
    useState<TenantPolicyBinding | null>(null);
  const [form] = Form.useForm();
  const [activeTab, setActiveTab] = useState("default");

  // Fetch all bindings
  const { data: allBindings, isLoading: bindingsLoading } = useQuery({
    queryKey: ["tenant-policy-bindings"],
    queryFn: () => tenantPolicyBindingAPI.listAll(),
  });

  // Fetch templates
  const { data: templates } = useQuery({
    queryKey: ["policy-templates"],
    queryFn: () => policyTemplateAPI.list(),
  });

  // Filter bindings by tenant and type
  const filteredBindings = allBindings?.filter((binding) => {
    const matchesTenant =
      !selectedTenant || binding.tenant_id === selectedTenant;
    const isDefault = !binding.customization_id;
    const matchesTab =
      activeTab === "all" ||
      (activeTab === "default" && isDefault) ||
      (activeTab === "customization" && !isDefault);
    return matchesTenant && matchesTab;
  });

  // Get unique tenants
  const tenants = Array.from(
    new Set(allBindings?.map((b) => b.tenant_id) || [])
  );

  const createBindingMutation = useMutation({
    mutationFn: (data: any) =>
      tenantPolicyBindingAPI.create(data.tenant_id, data.binding),
    onSuccess: () => {
      message.success("Policy binding created successfully");
      queryClient.invalidateQueries({ queryKey: ["tenant-policy-bindings"] });
      setIsModalVisible(false);
      form.resetFields();
    },
    onError: () => {
      message.error("Failed to create binding");
    },
  });

  const generatePolicyMutation = useMutation({
    mutationFn: (bindingId: string) =>
      tenantPolicyBindingAPI.generatePolicy(bindingId),
    onSuccess: () => {
      message.success("Policy generated successfully");
      queryClient.invalidateQueries({ queryKey: ["tenant-policy-bindings"] });
    },
    onError: () => {
      message.error("Failed to generate policy");
    },
  });

  const updateBindingMutation = useMutation({
    mutationFn: ({ id, data }: { id: string; data: any }) =>
      tenantPolicyBindingAPI.update(id, data),
    onSuccess: () => {
      message.success("Binding updated successfully");
      queryClient.invalidateQueries({ queryKey: ["tenant-policy-bindings"] });
      setIsModalVisible(false);
      setEditingBinding(null);
      form.resetFields();
    },
    onError: () => {
      message.error("Failed to update binding");
    },
  });

  // Prefill form when editing
  React.useEffect(() => {
    if (editingBinding && isModalVisible) {
      const formatJsonField = (field: any): string => {
        if (field === null || field === undefined) return "";
        if (typeof field === "string") return field;
        try {
          return JSON.stringify(field, null, 2);
        } catch (e) {
          return String(field);
        }
      };

      form.setFieldsValue({
        tenant_id: editingBinding.tenant_id,
        policy_template_id: editingBinding.policy_template_id,
        customization_id: editingBinding.customization_id || "",
        binding_name: editingBinding.binding_name,
        priority: editingBinding.priority,
        parameters: formatJsonField(editingBinding.parameters),
        auto_regenerate: editingBinding.auto_regenerate,
      });
    }
  }, [editingBinding, isModalVisible, form]);

  const deleteBindingMutation = useMutation({
    mutationFn: (bindingId: string) => tenantPolicyBindingAPI.delete(bindingId),
    onSuccess: () => {
      message.success("Binding deleted successfully");
      queryClient.invalidateQueries({ queryKey: ["tenant-policy-bindings"] });
    },
    onError: () => {
      message.error("Failed to delete binding");
    },
  });

  const handleSubmit = (values: any) => {
    if (editingBinding) {
      // Update existing binding
      const updateData = {
        parameters: JSON.parse(values.parameters || "{}"),
        binding_name: values.binding_name,
        priority: values.priority || 100,
        auto_regenerate: values.auto_regenerate !== false,
        is_active: true,
      };
      updateBindingMutation.mutate({
        id: editingBinding.id,
        data: updateData,
      });
    } else {
      // Create new binding
      const bindingData = {
        tenant_id: values.tenant_id,
        binding: {
          policy_template_id: values.policy_template_id,
          customization_id: values.customization_id || null,
          parameters: JSON.parse(values.parameters || "{}"),
          binding_name: values.binding_name,
          priority: values.priority || 100,
          auto_regenerate: values.auto_regenerate !== false,
        },
      };
      createBindingMutation.mutate(bindingData);
    }
  };

  const columns = [
    {
      title: "Tenant ID",
      dataIndex: "tenant_id",
      key: "tenant_id",
      width: "12%",
    },
    {
      title: "Template",
      dataIndex: "policy_template",
      key: "policy_template",
      width: "18%",
      render: (template: PolicyTemplate) => (
        <Space direction="vertical" size={0}>
          <strong>{template?.name || "N/A"}</strong>
          {template && (
            <Tag
              color={
                template.category === "SECURITY"
                  ? "red"
                  : template.category === "ACCESS_CONTROL"
                  ? "orange"
                  : "green"
              }
            >
              {template.category.replace("_", " ")}
            </Tag>
          )}
        </Space>
      ),
    },
    {
      title: "Scope",
      key: "scope",
      width: "12%",
      render: (_: any, record: TenantPolicyBinding) => {
        if (record.customization_id) {
          return (
            <Tag color="purple">
              Customization
              <br />
              <small>{record.customization_id}</small>
            </Tag>
          );
        }
        return <Tag color="blue">Default</Tag>;
      },
    },
    {
      title: "Binding Name",
      dataIndex: "binding_name",
      key: "binding_name",
      width: "15%",
    },
    {
      title: "Priority",
      dataIndex: "priority",
      key: "priority",
      width: "8%",
      render: (priority: number) => (
        <Badge
          count={priority}
          style={{ backgroundColor: priority > 100 ? "#52c41a" : "#1890ff" }}
        />
      ),
    },
    {
      title: "Status",
      dataIndex: "generation_status",
      key: "generation_status",
      width: "12%",
      render: (status: string) => {
        const colors: Record<string, string> = {
          PENDING: "processing",
          GENERATED: "success",
          FAILED: "error",
          NEEDS_REGENERATION: "warning",
        };
        return <Tag color={colors[status]}>{status}</Tag>;
      },
    },
    {
      title: "Active",
      dataIndex: "is_active",
      key: "is_active",
      width: "8%",
      render: (active: boolean) => (
        <Tag color={active ? "green" : "default"}>{active ? "YES" : "NO"}</Tag>
      ),
    },
    {
      title: "Actions",
      key: "actions",
      width: "15%",
      render: (_: any, record: TenantPolicyBinding) => (
        <Space size="small">
          {(record.generation_status === "PENDING" ||
            record.generation_status === "NEEDS_REGENERATION") && (
            <Tooltip title="Generate Policy">
              <Button
                type="primary"
                size="small"
                icon={<PlayCircleOutlined />}
                onClick={() => generatePolicyMutation.mutate(record.id)}
              />
            </Tooltip>
          )}
          {record.generation_status === "GENERATED" && (
            <Tooltip title="Regenerate Policy">
              <Button
                size="small"
                icon={<ReloadOutlined />}
                onClick={() => generatePolicyMutation.mutate(record.id)}
              />
            </Tooltip>
          )}
          <Tooltip title="Edit Parameters">
            <Button
              size="small"
              icon={<SettingOutlined />}
              onClick={() => {
                // Format JSON parameters for display
                const formatJsonField = (field: any): string => {
                  if (field === null || field === undefined) return "";
                  if (typeof field === "string") return field;
                  try {
                    return JSON.stringify(field, null, 2);
                  } catch (e) {
                    return String(field);
                  }
                };

                // Set form values immediately
                form.setFieldsValue({
                  tenant_id: record.tenant_id,
                  policy_template_id: record.policy_template_id,
                  customization_id: record.customization_id || "",
                  binding_name: record.binding_name || "",
                  priority: record.priority,
                  parameters: formatJsonField(record.parameters),
                  auto_regenerate: record.auto_regenerate !== false,
                });

                setEditingBinding(record);
                setIsModalVisible(true);
              }}
            />
          </Tooltip>
          <Popconfirm
            title="Delete this binding?"
            onConfirm={() => deleteBindingMutation.mutate(record.id)}
          >
            <Tooltip title="Delete Binding">
              <Button size="small" danger icon={<DeleteOutlined />} />
            </Tooltip>
          </Popconfirm>
        </Space>
      ),
    },
  ];

  return (
    <div>
      <Card
        title={
          <div
            style={{
              display: "flex",
              justifyContent: "space-between",
              alignItems: "center",
            }}
          >
            <h2 style={{ margin: 0 }}>Tenant Policy Bindings</h2>
            <Button
              type="primary"
              icon={<PlusOutlined />}
              onClick={() => {
                setEditingBinding(null);
                form.resetFields();
                setIsModalVisible(true);
              }}
            >
              Create Binding
            </Button>
          </div>
        }
        extra={
          <Select
            placeholder="Filter by tenant..."
            style={{ width: 250 }}
            onChange={setSelectedTenant}
            value={selectedTenant}
            allowClear
          >
            {tenants.map((tenant) => (
              <Option key={tenant} value={tenant}>
                {tenant}
              </Option>
            ))}
          </Select>
        }
      >
        <Tabs activeKey={activeTab} onChange={setActiveTab}>
          <Tabs.TabPane tab="All Bindings" key="all" />
          <Tabs.TabPane
            tab={
              <span>
                <Tag color="blue">Default Policies</Tag>
              </span>
            }
            key="default"
          />
          <Tabs.TabPane
            tab={
              <span>
                <Tag color="purple">Customization Policies</Tag>
              </span>
            }
            key="customization"
          />
        </Tabs>

        <Table
          columns={columns}
          dataSource={filteredBindings}
          loading={bindingsLoading}
          rowKey="id"
          pagination={{
            pageSize: 10,
            showTotal: (total) => `Total ${total} bindings`,
          }}
          style={{ marginTop: 16 }}
        />
      </Card>

      <Modal
        title={editingBinding ? "Edit Policy Binding" : "Create Policy Binding"}
        open={isModalVisible}
        onCancel={() => {
          setIsModalVisible(false);
          setEditingBinding(null);
          form.resetFields();
        }}
        footer={null}
        width={700}
      >
        <Form
          form={form}
          layout="vertical"
          onFinish={handleSubmit}
          initialValues={{
            priority: 100,
            auto_regenerate: true,
          }}
        >
          <Form.Item
            label="Tenant ID"
            name="tenant_id"
            rules={[{ required: true, message: "Please enter tenant ID" }]}
          >
            <Input placeholder="e.g., acme-corp" disabled={!!editingBinding} />
          </Form.Item>

          <Form.Item
            label="Policy Template"
            name="policy_template_id"
            rules={[{ required: true, message: "Please select a template" }]}
          >
            <Select
              placeholder="Select policy template"
              disabled={!!editingBinding}
            >
              {templates?.map((template) => (
                <Option key={template.id} value={template.id}>
                  <Space>
                    <Tag
                      color={
                        template.category === "SECURITY"
                          ? "red"
                          : template.category === "ACCESS_CONTROL"
                          ? "orange"
                          : "green"
                      }
                    >
                      {template.category.replace("_", " ")}
                    </Tag>
                    {template.name}
                  </Space>
                </Option>
              ))}
            </Select>
          </Form.Item>

          <Form.Item
            label="Customization ID (Optional)"
            name="customization_id"
            tooltip="Leave empty for default tenant policies"
          >
            <Input placeholder="e.g., C123 (leave empty for default)" />
          </Form.Item>

          <Form.Item label="Binding Name" name="binding_name">
            <Input placeholder="Optional friendly name" />
          </Form.Item>

          <Form.Item
            label="Priority"
            name="priority"
            tooltip="Higher priority = evaluated first"
          >
            <Input type="number" placeholder="100" />
          </Form.Item>

          <Form.Item
            label="Parameters (JSON)"
            name="parameters"
            rules={[{ required: true, message: "Please enter parameters" }]}
          >
            <TextArea
              rows={8}
              placeholder='{"TIER": "enterprise", "ALLOWED_ROUTES": ["/api/*"]}'
              style={{ fontFamily: "monospace" }}
            />
          </Form.Item>

          <Form.Item>
            <Space>
              <Button
                type="primary"
                htmlType="submit"
                loading={
                  createBindingMutation.isPending ||
                  updateBindingMutation.isPending
                }
              >
                {editingBinding ? "Update Binding" : "Create Binding"}
              </Button>
              <Button
                onClick={() => {
                  setIsModalVisible(false);
                  setEditingBinding(null);
                  form.resetFields();
                }}
              >
                Cancel
              </Button>
            </Space>
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
}
