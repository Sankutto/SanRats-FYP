import React, { useState } from "react";
import { useParams } from "react-router-dom";
import {
  Card,
  Table,
  Button,
  Space,
  Popconfirm,
  message,
  Modal,
  Form,
  Input,
  Select,
  Switch,
  InputNumber,
} from "antd";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { PlusOutlined, DeleteOutlined } from "@ant-design/icons";
import { tenantConfigAPI } from "../services/tenantConfigAPI";

export default function TenantRoutePoliciesPage() {
  const { tenantId } = useParams<{ tenantId: string }>();
  const queryClient = useQueryClient();
  const [isModalVisible, setIsModalVisible] = useState(false);
  const [form] = Form.useForm();

  const { data: policies, isLoading } = useQuery({
    queryKey: ["tenant-route-policies", tenantId],
    queryFn: () => tenantConfigAPI.listRoutePolicies(tenantId!),
  });

  const { data: tenantConfig } = useQuery({
    queryKey: ["tenant-config", tenantId],
    queryFn: () => tenantConfigAPI.get(tenantId!),
  });

  const createMutation = useMutation({
    mutationFn: (values: any) =>
      tenantConfigAPI.addRoutePolicy(tenantId!, values),
    onSuccess: () => {
      message.success("Route policy added");
      queryClient.invalidateQueries({
        queryKey: ["tenant-route-policies", tenantId],
      });
      setIsModalVisible(false);
      form.resetFields();
    },
    onError: () => {
      message.error("Failed to add route policy");
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (policyId: string) =>
      tenantConfigAPI.deleteRoutePolicy(policyId),
    onSuccess: () => {
      message.success("Route policy deleted");
      queryClient.invalidateQueries({
        queryKey: ["tenant-route-policies", tenantId],
      });
    },
    onError: () => {
      message.error("Failed to delete route policy");
    },
  });

  const columns = [
    {
      title: "Route Pattern",
      dataIndex: "route_pattern",
      key: "route_pattern",
      render: (pattern: string) => <code>{pattern}</code>,
    },
    {
      title: "Method",
      dataIndex: "method",
      key: "method",
    },
    {
      title: "Allowed",
      dataIndex: "allowed",
      key: "allowed",
      render: (allowed: boolean) => (
        <span style={{ color: allowed ? "green" : "red" }}>
          {allowed ? "Yes" : "No"}
        </span>
      ),
    },
    {
      title: "Require Auth",
      dataIndex: "require_auth",
      key: "require_auth",
      render: (auth: boolean) => (auth ? "Yes" : "No"),
    },
    {
      title: "Custom Rate Limit",
      dataIndex: "custom_rate_limit",
      key: "custom_rate_limit",
      render: (limit?: number) => limit || "-",
    },
    {
      title: "Description",
      dataIndex: "description",
      key: "description",
    },
    {
      title: "Actions",
      key: "actions",
      render: (_: any, record: any) => (
        <Popconfirm
          title="Delete this route policy?"
          onConfirm={() => deleteMutation.mutate(record.id)}
        >
          <Button type="link" danger icon={<DeleteOutlined />}>
            Delete
          </Button>
        </Popconfirm>
      ),
    },
  ];

  const handleSubmit = async (values: any) => {
    await createMutation.mutateAsync(values);
  };

  return (
    <div>
      <Card>
        <div style={{ marginBottom: 16 }}>
          <h1>Route Policies for {tenantConfig?.tenant_name}</h1>
          <p style={{ color: "#666" }}>
            Tenant ID: <code>{tenantId}</code> | Tier:{" "}
            <strong>{tenantConfig?.tier}</strong>
          </p>
        </div>

        <Button
          type="primary"
          icon={<PlusOutlined />}
          onClick={() => setIsModalVisible(true)}
          style={{ marginBottom: 16 }}
        >
          Add Route Policy
        </Button>

        <Table
          columns={columns}
          dataSource={policies}
          loading={isLoading}
          rowKey="id"
          pagination={{ pageSize: 10 }}
        />
      </Card>

      <Modal
        title="Add Route Policy"
        open={isModalVisible}
        onCancel={() => {
          setIsModalVisible(false);
          form.resetFields();
        }}
        footer={null}
      >
        <Form
          form={form}
          layout="vertical"
          onFinish={handleSubmit}
          initialValues={{
            method: "GET",
            allowed: true,
            require_auth: true,
          }}
        >
          <Form.Item
            label="Route Pattern"
            name="route_pattern"
            rules={[{ required: true, message: "Please enter route pattern" }]}
          >
            <Input placeholder="/api/users/*" />
          </Form.Item>

          <Form.Item
            label="HTTP Method"
            name="method"
            rules={[{ required: true }]}
          >
            <Select>
              <Select.Option value="*">All Methods</Select.Option>
              <Select.Option value="GET">GET</Select.Option>
              <Select.Option value="POST">POST</Select.Option>
              <Select.Option value="PUT">PUT</Select.Option>
              <Select.Option value="DELETE">DELETE</Select.Option>
              <Select.Option value="PATCH">PATCH</Select.Option>
            </Select>
          </Form.Item>

          <Form.Item label="Allowed" name="allowed" valuePropName="checked">
            <Switch />
          </Form.Item>

          <Form.Item
            label="Require Authentication"
            name="require_auth"
            valuePropName="checked"
          >
            <Switch />
          </Form.Item>

          <Form.Item
            label="Custom Rate Limit (optional)"
            name="custom_rate_limit"
          >
            <InputNumber
              placeholder="Override tenant default"
              style={{ width: "100%" }}
            />
          </Form.Item>

          <Form.Item label="Description" name="description">
            <Input.TextArea
              rows={3}
              placeholder="Describe this route policy..."
            />
          </Form.Item>

          <Space>
            <Button
              type="primary"
              htmlType="submit"
              loading={createMutation.isPending}
            >
              Add Policy
            </Button>
            <Button
              onClick={() => {
                setIsModalVisible(false);
                form.resetFields();
              }}
            >
              Cancel
            </Button>
          </Space>
        </Form>
      </Modal>
    </div>
  );
}
