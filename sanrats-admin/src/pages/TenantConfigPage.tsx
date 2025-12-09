import React from "react";
import {
  Table,
  Button,
  Tag,
  Space,
  Popconfirm,
  message,
  Card,
  Badge,
  Tooltip,
} from "antd";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  EditOutlined,
  DeleteOutlined,
  EyeOutlined,
  ThunderboltOutlined,
  SafetyOutlined,
  DatabaseOutlined,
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
      message.success("Tenant deleted successfully");
      queryClient.invalidateQueries({ queryKey: ["tenant-configs"] });
    },
    onError: () => {
      message.error("Failed to delete tenant");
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
      title: "Tenant",
      key: "tenant",
      render: (_: any, record: TenantConfig) => (
        <div>
          <div style={{ fontWeight: 500 }}>{record.tenant_name}</div>
          <code style={{ fontSize: "12px", color: "#999" }}>
            {record.tenant_id}
          </code>
        </div>
      ),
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
        <Badge
          status={
            status === "active"
              ? "success"
              : status === "suspended"
              ? "warning"
              : "default"
          }
          text={status.toUpperCase()}
        />
      ),
    },
    {
      title: "Features",
      key: "features",
      render: (_: any, record: TenantConfig) => (
        <Space>
          <Tooltip title="Rate Limiting">
            <Tag icon={<ThunderboltOutlined />} color="blue">
              {record.rate_limit_per_minute}/min
            </Tag>
          </Tooltip>
          {record.circuit_breaker_enabled && (
            <Tooltip title="Circuit Breaker Enabled">
              <Tag icon={<SafetyOutlined />} color="green">
                CB
              </Tag>
            </Tooltip>
          )}
          {record.cache_enabled && (
            <Tooltip title="Cache Enabled">
              <Tag icon={<DatabaseOutlined />} color="cyan">
                Cache
              </Tag>
            </Tooltip>
          )}
        </Space>
      ),
    },
    {
      title: "Extensions",
      dataIndex: "enabled_extensions",
      key: "enabled_extensions",
      render: (extensions: string[]) => (
        <Space size={[0, 4]} wrap>
          {extensions?.length > 0 ? (
            <>
              {extensions.slice(0, 2).map((ext) => (
                <Tag key={ext}>{ext}</Tag>
              ))}
              {extensions.length > 2 && (
                <Tooltip title={extensions.slice(2).join(", ")}>
                  <Tag>+{extensions.length - 2}</Tag>
                </Tooltip>
              )}
            </>
          ) : (
            <span style={{ color: "#999" }}>None</span>
          )}
        </Space>
      ),
    },
    {
      title: "Actions",
      key: "actions",
      width: 200,
      render: (_: any, record: TenantConfig) => (
        <Space>
          <Tooltip title="View Details">
            <Button
              type="link"
              size="small"
              icon={<EyeOutlined />}
              onClick={() =>
                navigate(`/observability/tenants/${record.tenant_id}`)
              }
            />
          </Tooltip>
          <Tooltip title="Edit Configuration">
            <Button
              type="link"
              size="small"
              icon={<EditOutlined />}
              onClick={() => navigate(`/tenants/${record.tenant_id}/edit`)}
            />
          </Tooltip>
          <Popconfirm
            title="Delete tenant?"
            description="This will permanently delete the tenant configuration."
            onConfirm={() => deleteMutation.mutate(record.tenant_id)}
            okText="Yes"
            cancelText="No"
          >
            <Tooltip title="Delete Tenant">
              <Button
                type="link"
                size="small"
                danger
                icon={<DeleteOutlined />}
              />
            </Tooltip>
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
            alignItems: "center",
          }}
        >
          <div>
            <h1 style={{ margin: 0 }}>Tenants</h1>
            <p style={{ margin: "4px 0 0 0", color: "#999" }}>
              Manage tenant configurations, rate limits, and features
            </p>
          </div>
          <Button type="primary" onClick={() => navigate("/tenants/create")}>
            + Create Tenant
          </Button>
        </div>

        <Table
          columns={columns}
          dataSource={configs}
          loading={isLoading}
          rowKey="id"
          pagination={{ pageSize: 10, showSizeChanger: true }}
        />
      </Card>
    </div>
  );
}
