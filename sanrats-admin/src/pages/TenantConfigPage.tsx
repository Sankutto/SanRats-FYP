import React from "react";
import { Table, Button, Tag, Space, Popconfirm, message, Card } from "antd";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  EditOutlined,
  DeleteOutlined,
  SettingOutlined,
} from "@ant-design/icons";
import { useNavigate } from "react-router-dom";
import { tenantConfigAPI, TenantConfig } from "../services/tenantConfigAPI";

export default function TenantConfigPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const { data: configs, isLoading } = useQuery({
    queryKey: ["tenant-configs"],
    queryFn: () => tenantConfigAPI.list(),
  });

  const deleteMutation = useMutation({
    mutationFn: (tenantId: string) => tenantConfigAPI.delete(tenantId),
    onSuccess: () => {
      message.success("Tenant configuration deleted");
      queryClient.invalidateQueries({ queryKey: ["tenant-configs"] });
    },
    onError: () => {
      message.error("Failed to delete configuration");
    },
  });

  const tierColors: Record<string, string> = {
    free: "default",
    basic: "blue",
    pro: "purple",
    enterprise: "gold",
  };

  const statusColors: Record<string, string> = {
    active: "success",
    suspended: "warning",
    inactive: "default",
  };

  const columns = [
    {
      title: "Tenant ID",
      dataIndex: "tenant_id",
      key: "tenant_id",
      render: (id: string) => <code>{id}</code>,
    },
    {
      title: "Tenant Name",
      dataIndex: "tenant_name",
      key: "tenant_name",
    },
    {
      title: "Tier",
      dataIndex: "tier",
      key: "tier",
      render: (tier: string) => (
        <Tag color={tierColors[tier]}>{tier.toUpperCase()}</Tag>
      ),
      filters: [
        { text: "Free", value: "free" },
        { text: "Basic", value: "basic" },
        { text: "Pro", value: "pro" },
        { text: "Enterprise", value: "enterprise" },
      ],
      onFilter: (value: any, record: TenantConfig) => record.tier === value,
    },
    {
      title: "Status",
      dataIndex: "status",
      key: "status",
      render: (status: string) => (
        <Tag color={statusColors[status]}>{status.toUpperCase()}</Tag>
      ),
    },
    {
      title: "Extensions",
      dataIndex: "enabled_extensions",
      key: "enabled_extensions",
      render: (extensions: string[]) => (
        <Space size={[0, 4]} wrap>
          {extensions?.slice(0, 3).map((ext) => (
            <Tag key={ext} color="blue">
              {ext}
            </Tag>
          ))}
          {extensions?.length > 3 && <Tag>+{extensions.length - 3} more</Tag>}
        </Space>
      ),
    },
    {
      title: "Rate Limit",
      key: "rate_limit",
      render: (_: any, record: TenantConfig) => (
        <div>
          <div>{record.rate_limit_per_minute}/min</div>
          <div style={{ fontSize: "12px", color: "#999" }}>
            {record.rate_limit_per_hour}/hour
          </div>
        </div>
      ),
    },
    {
      title: "Circuit Breaker",
      dataIndex: "circuit_breaker_enabled",
      key: "circuit_breaker_enabled",
      render: (enabled: boolean) => (
        <Tag color={enabled ? "green" : "default"}>
          {enabled ? "Enabled" : "Disabled"}
        </Tag>
      ),
    },
    {
      title: "Actions",
      key: "actions",
      render: (_: any, record: TenantConfig) => (
        <Space>
          <Button
            type="link"
            icon={<EditOutlined />}
            onClick={() => navigate(`/tenants/${record.tenant_id}/edit`)}
          >
            Edit
          </Button>
          <Button
            type="link"
            icon={<SettingOutlined />}
            onClick={() => navigate(`/tenants/${record.tenant_id}/routes`)}
          >
            Routes
          </Button>
          <Popconfirm
            title="Delete this tenant configuration?"
            description="This action cannot be undone."
            onConfirm={() => deleteMutation.mutate(record.tenant_id)}
          >
            <Button type="link" danger icon={<DeleteOutlined />}>
              Delete
            </Button>
          </Popconfirm>
        </Space>
      ),
    },
  ];

  return (
    <div>
      <Card>
        <div
          style={{
            marginBottom: 16,
            display: "flex",
            justifyContent: "space-between",
          }}
        >
          <h1>Tenant Configurations</h1>
          <Button type="primary" onClick={() => navigate("/tenants/create")}>
            Create Tenant Configuration
          </Button>
        </div>

        <Table
          columns={columns}
          dataSource={configs}
          loading={isLoading}
          rowKey="id"
          pagination={{ pageSize: 10 }}
        />
      </Card>
    </div>
  );
}
