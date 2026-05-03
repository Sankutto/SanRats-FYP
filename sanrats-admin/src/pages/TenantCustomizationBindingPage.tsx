import React, { useState, useEffect } from "react";
import {
  Table,
  Button,
  Modal,
  Form,
  Select,
  Tag,
  Space,
  Typography,
  Row,
  Col,
  Card,
  Popconfirm,
  message,
  Tooltip,
} from "antd";
import {
  PlusOutlined,
  ReloadOutlined,
  LinkOutlined,
  DisconnectOutlined,
  CheckCircleOutlined,
} from "@ant-design/icons";
import type { ColumnsType } from "antd/es/table";
import bindingAPI, { BindingRecord } from "../api/bindingAPI";
import customizationAPI, { Customization } from "../api/customizationAPI";
import { tenantConfigAPI, TenantConfig } from "../services/tenantConfigAPI";

const { Title, Text } = Typography;

const TenantCustomizationBindingPage: React.FC = () => {
  const [bindings, setBindings] = useState<BindingRecord[]>([]);
  const [tenants, setTenants] = useState<TenantConfig[]>([]);
  const [customizations, setCustomizations] = useState<Customization[]>([]);
  const [filteredTenantId, setFilteredTenantId] = useState<string | undefined>();
  const [loading, setLoading] = useState(false);
  const [modalOpen, setModalOpen] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [form] = Form.useForm();
  const selectedTenantInForm = Form.useWatch("tenant_id", form);

  const fetchBindings = async (tenantId?: string) => {
    setLoading(true);
    try {
      const data = await bindingAPI.listBindings(tenantId);
      setBindings(data);
    } catch {
      message.error("Failed to load bindings");
    } finally {
      setLoading(false);
    }
  };

  const fetchTenants = async () => {
    try {
      const data = await tenantConfigAPI.list();
      setTenants(data);
    } catch {
      message.error("Failed to load tenants");
    }
  };

  const fetchCustomizationsForTenant = async (tenantId: string) => {
    try {
      const data = await customizationAPI.getCustomizationsByTenant(tenantId);
      setCustomizations(data.filter((c) => c.status === "Approved"));
    } catch {
      setCustomizations([]);
    }
  };

  useEffect(() => {
    fetchTenants();
    fetchBindings();
  }, []);

  useEffect(() => {
    fetchBindings(filteredTenantId);
  }, [filteredTenantId]);

  useEffect(() => {
    if (selectedTenantInForm) {
      form.setFieldValue("customization_id", undefined);
      fetchCustomizationsForTenant(selectedTenantInForm);
    } else {
      setCustomizations([]);
    }
  }, [selectedTenantInForm]);

  const handleCreate = async (values: { tenant_id: string; customization_id: string }) => {
    setSubmitting(true);
    try {
      await bindingAPI.createBinding(values.tenant_id, values.customization_id);
      message.success("Binding created successfully");
      setModalOpen(false);
      form.resetFields();
      fetchBindings(filteredTenantId);
    } catch {
      message.error("Failed to create binding");
    } finally {
      setSubmitting(false);
    }
  };

  const handleDeactivate = async (record: BindingRecord) => {
    try {
      await bindingAPI.deactivateBinding(record.tenant_id, record.customization_id);
      message.success("Binding deactivated");
      fetchBindings(filteredTenantId);
    } catch {
      message.error("Failed to deactivate binding");
    }
  };

  const handleReactivate = async (record: BindingRecord) => {
    try {
      await bindingAPI.reactivateBinding(record.tenant_id, record.customization_id);
      message.success("Binding reactivated");
      fetchBindings(filteredTenantId);
    } catch {
      message.error("Failed to reactivate binding");
    }
  };

  const columns: ColumnsType<BindingRecord> = [
    {
      title: "Tenant ID",
      dataIndex: "tenant_id",
      key: "tenant_id",
      render: (text: string) => (
        <Text strong style={{ fontFamily: "monospace" }}>
          {text}
        </Text>
      ),
    },
    {
      title: "Customization ID",
      dataIndex: "customization_id",
      key: "customization_id",
      render: (text: string) => (
        <Text style={{ fontFamily: "monospace" }}>{text}</Text>
      ),
    },
    {
      title: "Status",
      dataIndex: "is_active",
      key: "is_active",
      render: (isActive: boolean) =>
        isActive ? (
          <Tag icon={<CheckCircleOutlined />} color="success">
            Active
          </Tag>
        ) : (
          <Tag color="default">Inactive</Tag>
        ),
    },
    {
      title: "Source",
      dataIndex: "binding_source",
      key: "binding_source",
      render: (src: string) => <Tag>{src}</Tag>,
    },
    {
      title: "Last Verified",
      dataIndex: "last_verified",
      key: "last_verified",
      render: (val: string) =>
        val ? new Date(val).toLocaleString() : "—",
    },
    {
      title: "Created",
      dataIndex: "created_at",
      key: "created_at",
      render: (val: string) =>
        val ? new Date(val).toLocaleDateString() : "—",
    },
    {
      title: "Actions",
      key: "actions",
      render: (_: unknown, record: BindingRecord) => (
        <Space size="small">
          {record.is_active ? (
            <Popconfirm
              title="Deactivate this binding?"
              description="The tenant will no longer pass customization validation for this customization."
              onConfirm={() => handleDeactivate(record)}
              okText="Deactivate"
              okButtonProps={{ danger: true }}
            >
              <Tooltip title="Deactivate">
                <Button
                  size="small"
                  danger
                  icon={<DisconnectOutlined />}
                >
                  Deactivate
                </Button>
              </Tooltip>
            </Popconfirm>
          ) : (
            <Popconfirm
              title="Reactivate this binding?"
              onConfirm={() => handleReactivate(record)}
              okText="Reactivate"
            >
              <Tooltip title="Reactivate">
                <Button
                  size="small"
                  icon={<LinkOutlined />}
                >
                  Reactivate
                </Button>
              </Tooltip>
            </Popconfirm>
          )}
        </Space>
      ),
    },
  ];

  const activeCount = bindings.filter((b) => b.is_active).length;
  const inactiveCount = bindings.length - activeCount;

  return (
    <div>
      <div
        style={{
          display: "flex",
          justifyContent: "space-between",
          alignItems: "flex-start",
          marginBottom: 24,
        }}
      >
        <div>
          <Title level={2} style={{ margin: 0 }}>
            Customization Bindings
          </Title>
          <Text type="secondary">
            Manage which customizations are bound to each tenant in the middleware
          </Text>
        </div>
        <Space>
          <Button
            icon={<ReloadOutlined />}
            onClick={() => fetchBindings(filteredTenantId)}
          >
            Refresh
          </Button>
          <Button
            type="primary"
            icon={<PlusOutlined />}
            onClick={() => setModalOpen(true)}
          >
            Add Binding
          </Button>
        </Space>
      </div>

      <Row gutter={16} style={{ marginBottom: 24 }}>
        <Col span={6}>
          <Card size="small" style={{ textAlign: "center" }}>
            <Title level={3} style={{ margin: 0 }}>
              {bindings.length}
            </Title>
            <Text type="secondary">Total</Text>
          </Card>
        </Col>
        <Col span={6}>
          <Card size="small" style={{ textAlign: "center" }}>
            <Title level={3} style={{ margin: 0, color: "#52c41a" }}>
              {activeCount}
            </Title>
            <Text type="secondary">Active</Text>
          </Card>
        </Col>
        <Col span={6}>
          <Card size="small" style={{ textAlign: "center" }}>
            <Title level={3} style={{ margin: 0, color: "#8c8c8c" }}>
              {inactiveCount}
            </Title>
            <Text type="secondary">Inactive</Text>
          </Card>
        </Col>
      </Row>

      <Card>
        <div style={{ marginBottom: 16 }}>
          <Select
            allowClear
            placeholder="Filter by tenant"
            style={{ width: 280 }}
            onChange={(val) => setFilteredTenantId(val)}
            options={tenants.map((t) => ({
              label: `${t.tenant_id} — ${t.tenant_name}`,
              value: t.tenant_id,
            }))}
          />
        </div>

        <Table
          columns={columns}
          dataSource={bindings}
          rowKey="id"
          loading={loading}
          pagination={{ pageSize: 15, showSizeChanger: true }}
          locale={{ emptyText: "No bindings found. Add one to get started." }}
        />
      </Card>

      <Modal
        title="Add Customization Binding"
        open={modalOpen}
        onCancel={() => {
          setModalOpen(false);
          form.resetFields();
          setCustomizations([]);
        }}
        footer={null}
        width={520}
      >
        <Text type="secondary" style={{ display: "block", marginBottom: 20 }}>
          Binding a customization to a tenant allows that tenant's requests to pass
          middleware customization validation for the selected customization ID.
        </Text>

        <Form form={form} layout="vertical" onFinish={handleCreate}>
          <Form.Item
            label="Tenant"
            name="tenant_id"
            rules={[{ required: true, message: "Select a tenant" }]}
          >
            <Select
              showSearch
              placeholder="Select tenant"
              optionFilterProp="label"
              options={tenants.map((t) => ({
                label: `${t.tenant_id} — ${t.tenant_name}`,
                value: t.tenant_id,
              }))}
            />
          </Form.Item>

          <Form.Item
            label="Customization"
            name="customization_id"
            rules={[{ required: true, message: "Select a customization" }]}
            help={
              selectedTenantInForm && customizations.length === 0
                ? "No approved customizations for this tenant. Create and approve one first."
                : undefined
            }
          >
            <Select
              showSearch
              placeholder={
                selectedTenantInForm
                  ? "Select customization"
                  : "Select a tenant first"
              }
              disabled={!selectedTenantInForm}
              optionFilterProp="label"
              options={customizations.map((c) => ({
                label: `${c.customization_id} — ${c.name}`,
                value: c.customization_id,
              }))}
            />
          </Form.Item>

          <Form.Item style={{ marginBottom: 0, marginTop: 8 }}>
            <Space style={{ width: "100%", justifyContent: "flex-end" }}>
              <Button
                onClick={() => {
                  setModalOpen(false);
                  form.resetFields();
                  setCustomizations([]);
                }}
              >
                Cancel
              </Button>
              <Button
                type="primary"
                htmlType="submit"
                loading={submitting}
                icon={<LinkOutlined />}
              >
                Create Binding
              </Button>
            </Space>
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
};

export default TenantCustomizationBindingPage;
