import React from "react";
import {
  Row,
  Col,
  Card,
  Statistic,
  Table,
  Tag,
  Progress,
  Alert,
  Spin,
  Badge,
} from "antd";
import { useQuery } from "@tanstack/react-query";
import {
  UserOutlined,
  RocketOutlined,
  ThunderboltOutlined,
  SafetyOutlined,
  WarningOutlined,
  CheckCircleOutlined,
  CloseCircleOutlined,
  ApiOutlined,
} from "@ant-design/icons";
import { tenantConfigAPI } from "../services/tenantConfigAPI";
import { policyAPI } from "../services/policyAPI";
import { observabilityAPI } from "../services/observabilityAPI";

export default function TenantDashboard() {
  const { data: tenants } = useQuery({
    queryKey: ["tenant-configs"],
    queryFn: () => tenantConfigAPI.list(),
  });

  const { data: policies } = useQuery({
    queryKey: ["policies"],
    queryFn: () => policyAPI.list(),
  });

  const { data: systemHealth, isLoading: healthLoading } = useQuery({
    queryKey: ["system-health"],
    queryFn: () => observabilityAPI.getSystemHealth(),
    refetchInterval: 30000, // Refresh every 30 seconds
  });

  const { data: metricsSummary } = useQuery({
    queryKey: ["metrics-summary"],
    queryFn: () => observabilityAPI.getMetricsSummary({ hours: "24" }),
    refetchInterval: 60000, // Refresh every minute
  });

  const { data: customizationPerformance } = useQuery({
    queryKey: ["customization-performance"],
    queryFn: () => observabilityAPI.getCustomizationPerformance(),
  });

  const { data: errorLogs } = useQuery({
    queryKey: ["error-logs"],
    queryFn: () => observabilityAPI.getErrorLogs({ limit: "10" }),
  });

  const activeTenants =
    tenants?.filter((t) => t.status === "active").length || 0;
  const totalPolicies = policies?.length || 0;
  const activePolicies = policies?.filter((p) => p.is_active).length || 0;
  const approvedPolicies =
    policies?.filter((p) => p.approval_status === "approved").length || 0;

  const totalCustomizations = customizationPerformance?.length || 0;
  const activeCustomizations =
    customizationPerformance?.filter((c) => c.is_active).length || 0;

  const totalRequests =
    metricsSummary?.find((m) => m.metric_type === "request")?.total_count || 0;
  const avgLatency =
    metricsSummary?.find((m) => m.metric_type === "latency")?.avg_value || 0;
  const totalErrors =
    metricsSummary?.reduce((sum, m) => sum + m.error_count, 0) || 0;

  const getHealthStatus = (status: string) => {
    switch (status) {
      case "healthy":
        return { icon: <CheckCircleOutlined />, color: "success" };
      case "degraded":
        return { icon: <WarningOutlined />, color: "warning" };
      case "down":
        return { icon: <CloseCircleOutlined />, color: "error" };
      default:
        return { icon: <WarningOutlined />, color: "default" };
    }
  };

  const tierDistribution = tenants?.reduce((acc: any, tenant) => {
    acc[tenant.tier] = (acc[tenant.tier] || 0) + 1;
    return acc;
  }, {});

  const tierData = Object.entries(tierDistribution || {}).map(
    ([tier, count]) => ({
      tier,
      count,
    })
  );

  const recentTenants = tenants?.slice(0, 5) || [];

  const tierColors: Record<string, string> = {
    free: "default",
    basic: "blue",
    pro: "purple",
    enterprise: "gold",
  };

  const columns = [
    {
      title: "Tenant",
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
    },
    {
      title: "Extensions",
      dataIndex: "enabled_extensions",
      key: "enabled_extensions",
      render: (extensions: string[]) => extensions?.length || 0,
    },
    {
      title: "Rate Limit",
      dataIndex: "rate_limit_per_minute",
      key: "rate_limit",
      render: (limit: number) => `${limit}/min`,
    },
  ];

  const customizationColumns = [
    {
      title: "Customization",
      dataIndex: "customization_name",
      key: "customization_name",
    },
    {
      title: "Service",
      dataIndex: "service_name",
      key: "service_name",
    },
    {
      title: "Executions",
      dataIndex: "execution_count",
      key: "execution_count",
      render: (count: number) => count.toLocaleString(),
    },
    {
      title: "Avg Latency",
      dataIndex: "average_latency_ms",
      key: "average_latency_ms",
      render: (latency: number) => `${latency.toFixed(2)}ms`,
    },
    {
      title: "Error Rate",
      dataIndex: "error_rate_percentage",
      key: "error_rate_percentage",
      render: (rate: number) => (
        <Tag color={rate > 5 ? "red" : rate > 1 ? "orange" : "green"}>
          {rate.toFixed(2)}%
        </Tag>
      ),
    },
    {
      title: "Status",
      dataIndex: "is_active",
      key: "is_active",
      render: (active: boolean) => (
        <Badge
          status={active ? "success" : "default"}
          text={active ? "Active" : "Inactive"}
        />
      ),
    },
  ];

  const errorColumns = [
    {
      title: "Time",
      dataIndex: "timestamp",
      key: "timestamp",
      render: (time: string) => new Date(time).toLocaleTimeString(),
    },
    {
      title: "Tenant",
      dataIndex: "tenant_id",
      key: "tenant_id",
      render: (id: string) => <code>{id}</code>,
    },
    {
      title: "Service",
      dataIndex: "service_name",
      key: "service_name",
    },
    {
      title: "Endpoint",
      dataIndex: "endpoint",
      key: "endpoint",
      render: (endpoint: string) => <code>{endpoint}</code>,
    },
    {
      title: "Error",
      dataIndex: "error_message",
      key: "error_message",
      ellipsis: true,
    },
  ];

  return (
    <div>
      <h1 style={{ marginBottom: 24 }}>Dashboard</h1>

      <Row gutter={16}>
        <Col span={6}>
          <Card>
            <Statistic
              title="Active Tenants"
              value={activeTenants}
              prefix={<UserOutlined />}
              valueStyle={{ color: "#3f8600" }}
            />
          </Card>
        </Col>
        <Col span={6}>
          <Card>
            <Statistic
              title="Active Customizations"
              value={activeCustomizations}
              suffix={`/ ${totalCustomizations}`}
              prefix={<ApiOutlined />}
              valueStyle={{ color: "#1890ff" }}
            />
          </Card>
        </Col>
        <Col span={6}>
          <Card>
            <Statistic
              title="Total Requests (24h)"
              value={totalRequests}
              prefix={<ThunderboltOutlined />}
              valueStyle={{ color: "#722ed1" }}
            />
          </Card>
        </Col>
        <Col span={6}>
          <Card>
            <Statistic
              title="Avg Latency"
              value={avgLatency.toFixed(2)}
              suffix="ms"
              prefix={<RocketOutlined />}
              valueStyle={{ color: avgLatency > 100 ? "#cf1322" : "#3f8600" }}
            />
          </Card>
        </Col>
      </Row>

      {/* System Health */}
      <Row gutter={16} style={{ marginTop: 24 }}>
        <Col span={24}>
          <Card title="System Health" loading={healthLoading}>
            <Row gutter={16}>
              {systemHealth?.map((component) => {
                const statusInfo = getHealthStatus(component.status);
                return (
                  <Col span={6} key={component.component_name}>
                    <Card size="small">
                      <div
                        style={{
                          display: "flex",
                          justifyContent: "space-between",
                          alignItems: "center",
                        }}
                      >
                        <div>
                          <div
                            style={{
                              fontWeight: "bold",
                              textTransform: "capitalize",
                            }}
                          >
                            {component.component_name}
                          </div>
                          <Tag
                            color={statusInfo.color}
                            icon={statusInfo.icon}
                            style={{ marginTop: 8 }}
                          >
                            {component.status.toUpperCase()}
                          </Tag>
                        </div>
                        <div
                          style={{
                            textAlign: "right",
                            fontSize: "12px",
                            color: "#666",
                          }}
                        >
                          <div>{component.response_time_ms.toFixed(1)}ms</div>
                          <div>CPU: {component.cpu.toFixed(1)}%</div>
                          <div>Mem: {component.memory.toFixed(1)}%</div>
                        </div>
                      </div>
                      {component.message && (
                        <div
                          style={{
                            marginTop: 8,
                            fontSize: "12px",
                            color: "#999",
                          }}
                        >
                          {component.message}
                        </div>
                      )}
                    </Card>
                  </Col>
                );
              })}
            </Row>
          </Card>
        </Col>
      </Row>

      {/* Metrics Summary */}
      <Row gutter={16} style={{ marginTop: 24 }}>
        <Col span={12}>
          <Card title="Metrics Summary (24h)">
            {metricsSummary && metricsSummary.length > 0 ? (
              metricsSummary.map((metric) => (
                <div key={metric.metric_type} style={{ marginBottom: 16 }}>
                  <div
                    style={{
                      display: "flex",
                      justifyContent: "space-between",
                      marginBottom: 8,
                    }}
                  >
                    <span
                      style={{
                        textTransform: "capitalize",
                        fontWeight: "bold",
                      }}
                    >
                      {metric.metric_type.replace("_", " ")}
                    </span>
                    <span>
                      {metric.total_count.toLocaleString()} events
                      {metric.error_count > 0 && (
                        <Tag color="red" style={{ marginLeft: 8 }}>
                          {metric.error_count} errors
                        </Tag>
                      )}
                    </span>
                  </div>
                  <div style={{ fontSize: "12px", color: "#666" }}>
                    Avg: {metric.avg_value.toFixed(2)} | Max:{" "}
                    {metric.max_value.toFixed(2)}
                  </div>
                  <Progress
                    percent={Math.min(
                      (metric.error_count / metric.total_count) * 100,
                      100
                    )}
                    status={metric.error_count > 0 ? "exception" : "success"}
                    showInfo={false}
                  />
                </div>
              ))
            ) : (
              <div
                style={{ textAlign: "center", padding: "20px", color: "#999" }}
              >
                No metrics data available
              </div>
            )}
          </Card>
        </Col>

        <Col span={12}>
          <Card title="Top Performing Customizations">
            <Table
              columns={customizationColumns}
              dataSource={customizationPerformance?.slice(0, 5)}
              rowKey="customization_id"
              pagination={false}
              size="small"
            />
          </Card>
        </Col>
      </Row>

      {/* Error Logs */}
      {totalErrors > 0 && (
        <Row gutter={16} style={{ marginTop: 24 }}>
          <Col span={24}>
            <Alert
              message={`${totalErrors} errors detected in the last 24 hours`}
              type="warning"
              showIcon
              icon={<WarningOutlined />}
              style={{ marginBottom: 16 }}
            />
            <Card title="Recent Error Logs">
              <Table
                columns={errorColumns}
                dataSource={errorLogs}
                rowKey="id"
                pagination={false}
                size="small"
              />
            </Card>
          </Col>
        </Row>
      )}

      <Row gutter={16} style={{ marginTop: 24 }}>
        <Col span={12}>
          <Card title="Tenant Distribution by Tier">
            {tierData.map((item: any) => (
              <div key={item.tier} style={{ marginBottom: 16 }}>
                <div
                  style={{
                    display: "flex",
                    justifyContent: "space-between",
                    marginBottom: 8,
                  }}
                >
                  <span>
                    <Tag color={tierColors[item.tier]}>
                      {item.tier.toUpperCase()}
                    </Tag>
                  </span>
                  <span>{item.count} tenants</span>
                </div>
                <Progress
                  percent={(item.count / (tenants?.length || 1)) * 100}
                  showInfo={false}
                  strokeColor={tierColors[item.tier]}
                />
              </div>
            ))}
          </Card>
        </Col>

        <Col span={12}>
          <Card title="Recent Tenants">
            <Table
              columns={columns}
              dataSource={recentTenants}
              rowKey="id"
              pagination={false}
              size="small"
            />
          </Card>
        </Col>
      </Row>
    </div>
  );
}
