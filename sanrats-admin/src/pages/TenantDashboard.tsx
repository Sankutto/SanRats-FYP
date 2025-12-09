import React from "react";
import {
  Row,
  Col,
  Card,
  Statistic,
  Table,
  Tag,
  Alert,
  Spin,
  Badge,
  Button,
  Space,
} from "antd";
import { useQuery } from "@tanstack/react-query";
import {
  UserOutlined,
  ThunderboltOutlined,
  SafetyOutlined,
  WarningOutlined,
  CheckCircleOutlined,
  ApiOutlined,
  EyeOutlined,
  PlusOutlined,
} from "@ant-design/icons";
import { useNavigate } from "react-router-dom";
import { tenantConfigAPI } from "../services/tenantConfigAPI";
import { observabilityAPI } from "../services/observabilityAPI";

export default function TenantDashboard() {
  const navigate = useNavigate();

  const { data: tenants, isLoading: tenantsLoading } = useQuery({
    queryKey: ["tenant-configs"],
    queryFn: () => tenantConfigAPI.list(),
  });

  const { data: systemHealth, isLoading: healthLoading } = useQuery({
    queryKey: ["system-health"],
    queryFn: () => observabilityAPI.getSystemHealth(),
    refetchInterval: 30000,
  });

  const { data: metricsSummary } = useQuery({
    queryKey: ["metrics-summary"],
    queryFn: () => observabilityAPI.getMetricsSummary({ hours: "24" }),
    refetchInterval: 60000,
  });

  const activeTenants = tenants?.filter((t) => t.status === "active") || [];
  const suspendedTenants =
    tenants?.filter((t) => t.status === "suspended") || [];

  // Parse system health (it may be an array with one object)
  const healthData = Array.isArray(systemHealth)
    ? systemHealth[0]
    : systemHealth;

  // Parse metrics summary (it may be an array)
  const metricsData = Array.isArray(metricsSummary)
    ? metricsSummary.reduce(
        (acc, m) => {
          acc.total_requests += m.total_count || 0;
          acc.error_count += m.error_count || 0;
          acc.avg_latency_ms = (acc.avg_latency_ms + (m.avg_value || 0)) / 2;
          return acc;
        },
        { total_requests: 0, error_count: 0, avg_latency_ms: 0 }
      )
    : metricsSummary || {
        total_requests: 0,
        error_count: 0,
        avg_latency_ms: 0,
      };

  if (tenantsLoading || healthLoading) {
    return (
      <div style={{ textAlign: "center", padding: "100px" }}>
        <Spin size="large" />
      </div>
    );
  }

  return (
    <div>
      <div style={{ marginBottom: 24 }}>
        <h1 style={{ margin: 0 }}>Dashboard</h1>
        <p style={{ color: "#999", marginTop: 4 }}>
          Overview of your API gateway system
        </p>
      </div>

      {/* Quick Actions */}
      <Card
        title="Quick Actions"
        style={{ marginBottom: 24 }}
        extra={
          <Button
            type="link"
            icon={<EyeOutlined />}
            onClick={() => navigate("/observability/tenants")}
          >
            View All Monitoring
          </Button>
        }
      >
        <Space size="middle">
          <Button
            type="primary"
            icon={<PlusOutlined />}
            onClick={() => navigate("/tenants/create")}
          >
            Create Tenant
          </Button>
          <Button
            icon={<ApiOutlined />}
            onClick={() => navigate("/tenant-bindings")}
          >
            Manage Policies
          </Button>
          <Button
            icon={<EyeOutlined />}
            onClick={() => navigate("/observability/tenants")}
          >
            View Monitoring
          </Button>
        </Space>
      </Card>

      {/* System Status */}
      {healthData && (
        <Alert
          message="System Status"
          description={
            <div>
              <Space>
                Database:{" "}
                <Badge
                  status={
                    healthData.database_status === "healthy"
                      ? "success"
                      : "error"
                  }
                  text={healthData.database_status}
                />
                Redis:{" "}
                <Badge
                  status={
                    healthData.redis_status === "healthy" ? "success" : "error"
                  }
                  text={healthData.redis_status}
                />
                Policy Engine:{" "}
                <Badge
                  status={
                    healthData.policy_engine_status === "healthy"
                      ? "success"
                      : "error"
                  }
                  text={healthData.policy_engine_status}
                />
              </Space>
            </div>
          }
          type={healthData.overall_status === "healthy" ? "success" : "warning"}
          showIcon
          style={{ marginBottom: 24 }}
        />
      )}

      {/* Statistics */}
      <Row gutter={[16, 16]} style={{ marginBottom: 24 }}>
        <Col xs={24} sm={12} lg={6}>
          <Card>
            <Statistic
              title="Total Tenants"
              value={tenants?.length || 0}
              prefix={<UserOutlined />}
              valueStyle={{ color: "#1890ff" }}
            />
            <div style={{ marginTop: 8, fontSize: 12, color: "#999" }}>
              {activeTenants.length} active
              {suspendedTenants.length > 0 &&
                `, ${suspendedTenants.length} suspended`}
            </div>
          </Card>
        </Col>
        <Col xs={24} sm={12} lg={6}>
          <Card>
            <Statistic
              title="Total Requests (24h)"
              value={metricsData.total_requests || 0}
              prefix={<ThunderboltOutlined />}
              valueStyle={{ color: "#52c41a" }}
            />
            <div style={{ marginTop: 8, fontSize: 12, color: "#999" }}>
              Avg latency: {metricsData.avg_latency_ms.toFixed(0)}ms
            </div>
          </Card>
        </Col>
        <Col xs={24} sm={12} lg={6}>
          <Card>
            <Statistic
              title="Success Rate"
              value={
                metricsData.total_requests
                  ? (
                      ((metricsData.total_requests -
                        (metricsData.error_count || 0)) /
                        metricsData.total_requests) *
                      100
                    ).toFixed(1)
                  : 100
              }
              suffix="%"
              prefix={<CheckCircleOutlined />}
              valueStyle={{ color: "#52c41a" }}
            />
          </Card>
        </Col>
        <Col xs={24} sm={12} lg={6}>
          <Card>
            <Statistic
              title="Errors (24h)"
              value={metricsData.error_count || 0}
              prefix={<WarningOutlined />}
              valueStyle={{
                color: (metricsData.error_count || 0) > 0 ? "#ff4d4f" : "#999",
              }}
            />
          </Card>
        </Col>
      </Row>

      {/* Recent Tenants */}
      <Card
        title="Recent Tenants"
        extra={
          <Button type="link" onClick={() => navigate("/tenants")}>
            View All
          </Button>
        }
      >
        <Table
          dataSource={tenants?.slice(0, 5)}
          rowKey="id"
          pagination={false}
          size="small"
          columns={[
            {
              title: "Tenant",
              key: "tenant",
              render: (_, record) => (
                <div>
                  <div style={{ fontWeight: 500 }}>{record.tenant_name}</div>
                  <code style={{ fontSize: 11, color: "#999" }}>
                    {record.tenant_id}
                  </code>
                </div>
              ),
            },
            {
              title: "Tier",
              dataIndex: "tier",
              key: "tier",
              render: (tier) => (
                <Tag
                  color={
                    tier === "enterprise"
                      ? "gold"
                      : tier === "pro"
                      ? "purple"
                      : tier === "basic"
                      ? "blue"
                      : "default"
                  }
                >
                  {tier.toUpperCase()}
                </Tag>
              ),
            },
            {
              title: "Status",
              dataIndex: "status",
              key: "status",
              render: (status) => (
                <Badge
                  status={
                    status === "active"
                      ? "success"
                      : status === "suspended"
                      ? "warning"
                      : "default"
                  }
                  text={status}
                />
              ),
            },
            {
              title: "Features",
              key: "features",
              render: (_, record) => (
                <Space size={[0, 4]}>
                  {record.circuit_breaker_enabled && (
                    <Tag icon={<SafetyOutlined />} color="green">
                      CB
                    </Tag>
                  )}
                  <Tag icon={<ThunderboltOutlined />}>
                    {record.rate_limit_per_minute}/min
                  </Tag>
                </Space>
              ),
            },
            {
              title: "Actions",
              key: "actions",
              render: (_, record) => (
                <Space>
                  <Button
                    type="link"
                    size="small"
                    onClick={() =>
                      navigate(`/observability/tenants/${record.tenant_id}`)
                    }
                  >
                    Monitor
                  </Button>
                  <Button
                    type="link"
                    size="small"
                    onClick={() =>
                      navigate(`/tenants/${record.tenant_id}/edit`)
                    }
                  >
                    Edit
                  </Button>
                </Space>
              ),
            },
          ]}
        />
      </Card>
    </div>
  );
}
