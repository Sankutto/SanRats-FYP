import React, { useState } from "react";
import { useParams } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import {
  Card,
  Row,
  Col,
  Statistic,
  Table,
  Tag,
  Tabs,
  Select,
  Space,
  Button,
  Typography,
  Spin,
  Empty,
  Timeline,
  Badge,
  Descriptions,
  Modal,
  Input,
} from "antd";
import {
  ReloadOutlined,
  CheckCircleOutlined,
  CloseCircleOutlined,
  ClockCircleOutlined,
  WarningOutlined,
  SearchOutlined,
} from "@ant-design/icons";
import { tenantObservabilityAPI } from "../services/tenantObservabilityAPI";

const { Title, Text } = Typography;
const { TabPane } = Tabs;

const TenantDetailPage: React.FC = () => {
  const { tenantId } = useParams<{ tenantId: string }>();
  const [timeRange, setTimeRange] = useState<number>(24);
  const [selectedRequestId, setSelectedRequestId] = useState<string>("");
  const [modalVisible, setModalVisible] = useState(false);

  const {
    data: overview,
    isLoading: overviewLoading,
    refetch: refetchOverview,
  } = useQuery({
    queryKey: ["tenant-overview", tenantId, timeRange],
    queryFn: () =>
      tenantObservabilityAPI.getTenantOverview(tenantId!, timeRange),
    enabled: !!tenantId,
  });

  const {
    data: requestTraces,
    isLoading: tracesLoading,
    refetch: refetchTraces,
  } = useQuery({
    queryKey: ["request-traces", tenantId],
    queryFn: () => tenantObservabilityAPI.getRequestTraces(tenantId!),
    enabled: !!tenantId,
  });

  const { data: policyActivity, isLoading: policyLoading } = useQuery({
    queryKey: ["policy-activity", tenantId, timeRange],
    queryFn: () =>
      tenantObservabilityAPI.getPolicyActivity(tenantId!, timeRange),
    enabled: !!tenantId,
  });

  const { data: violations, isLoading: violationsLoading } = useQuery({
    queryKey: ["policy-violations", tenantId],
    queryFn: () => tenantObservabilityAPI.getPolicyViolations(tenantId!),
    enabled: !!tenantId,
  });

  const { data: customizationComparison } = useQuery({
    queryKey: ["customization-comparison", tenantId, timeRange],
    queryFn: () =>
      tenantObservabilityAPI.getCustomizationComparison(tenantId!, timeRange),
    enabled: !!tenantId,
  });

  const { data: middlewareFlow } = useQuery({
    queryKey: ["middleware-flow", tenantId, selectedRequestId],
    queryFn: () =>
      tenantObservabilityAPI.getMiddlewareFlow(tenantId!, selectedRequestId),
    enabled: !!tenantId && !!selectedRequestId,
  });

  const requestColumns = [
    {
      title: "Timestamp",
      dataIndex: "timestamp",
      key: "timestamp",
      render: (date: string) => new Date(date).toLocaleString(),
    },
    {
      title: "Customization",
      dataIndex: "customization_id",
      key: "customization_id",
      render: (id: string) =>
        id ? <Tag color="purple">{id}</Tag> : <Tag>Default</Tag>,
    },
    {
      title: "Endpoint",
      dataIndex: "endpoint",
      key: "endpoint",
      render: (text: string, record: any) => (
        <Space direction="vertical" size={0}>
          <Text code>{record.method}</Text>
          <Text>{text}</Text>
        </Space>
      ),
    },
    {
      title: "Status",
      dataIndex: "status",
      key: "status",
      render: (status: string) => {
        const color =
          status === "success"
            ? "success"
            : status === "error"
            ? "error"
            : "warning";
        const icon =
          status === "success" ? <CheckCircleOutlined /> : <WarningOutlined />;
        return (
          <Tag color={color} icon={icon}>
            {status.toUpperCase()}
          </Tag>
        );
      },
    },
    {
      title: "Latency",
      dataIndex: "latency_ms",
      key: "latency_ms",
      render: (ms: number) => <Text>{ms.toFixed(2)} ms</Text>,
    },
    {
      title: "Policy",
      dataIndex: "policy_result",
      key: "policy_result",
      render: (result: string) => {
        if (!result) return <Tag>—</Tag>;
        return result === "allow" ? (
          <Tag color="green">ALLOW</Tag>
        ) : (
          <Tag color="red">DENY</Tag>
        );
      },
    },
    {
      title: "Actions",
      key: "actions",
      render: (_: any, record: any) => (
        <Button
          size="small"
          icon={<SearchOutlined />}
          onClick={() => {
            setSelectedRequestId(record.request_id);
            setModalVisible(true);
          }}
        >
          Flow
        </Button>
      ),
    },
  ];

  const policyActivityColumns = [
    {
      title: "Time",
      dataIndex: "resolved_at",
      key: "resolved_at",
      render: (date: string) => new Date(date).toLocaleTimeString(),
    },
    {
      title: "Customization",
      dataIndex: "customization_id",
      key: "customization_id",
      render: (id: string) =>
        id ? <Tag color="purple">{id}</Tag> : <Tag>Default</Tag>,
    },
    {
      title: "Path",
      dataIndex: "path",
      key: "path",
      render: (text: string, record: any) => `${record.method} ${text}`,
    },
    {
      title: "Policies",
      dataIndex: "policies_count",
      key: "policies_count",
      render: (count: number) => <Badge count={count} showZero />,
    },
    {
      title: "Result",
      dataIndex: "result",
      key: "result",
      render: (result: string) => {
        return result === "allow" ? (
          <Tag color="green" icon={<CheckCircleOutlined />}>
            ALLOW
          </Tag>
        ) : (
          <Tag color="red" icon={<CloseCircleOutlined />}>
            DENY
          </Tag>
        );
      },
    },
    {
      title: "Evaluation Time",
      dataIndex: "evaluation_ms",
      key: "evaluation_ms",
      render: (ms: number) => `${ms?.toFixed(2) || 0} ms`,
    },
  ];

  const customizationColumns = [
    {
      title: "Customization ID",
      dataIndex: "customization_id",
      key: "customization_id",
      render: (id: string) =>
        id === "default" ? <Tag>Default</Tag> : <Tag color="purple">{id}</Tag>,
    },
    {
      title: "Requests",
      dataIndex: "request_count",
      key: "request_count",
      sorter: (a: any, b: any) => a.request_count - b.request_count,
    },
    {
      title: "Avg Latency",
      dataIndex: "avg_latency_ms",
      key: "avg_latency_ms",
      render: (ms: number) => `${ms?.toFixed(2) || 0} ms`,
      sorter: (a: any, b: any) => a.avg_latency_ms - b.avg_latency_ms,
    },
    {
      title: "Error Rate",
      dataIndex: "error_rate",
      key: "error_rate",
      render: (rate: number) => {
        const color = rate > 10 ? "red" : rate > 5 ? "orange" : "green";
        return <Tag color={color}>{rate?.toFixed(2) || 0}%</Tag>;
      },
    },
    {
      title: "Policy Denial Rate",
      dataIndex: "policy_denial_rate",
      key: "policy_denial_rate",
      render: (rate: number) => `${rate?.toFixed(2) || 0}%`,
    },
    {
      title: "Unique Endpoints",
      dataIndex: "unique_endpoints",
      key: "unique_endpoints",
    },
  ];

  if (!tenantId) {
    return <Empty description="Tenant ID not provided" />;
  }

  return (
    <div style={{ padding: "24px" }}>
      <Space
        style={{
          marginBottom: 24,
          width: "100%",
          justifyContent: "space-between",
        }}
      >
        <div>
          <Title level={2}>Tenant: {tenantId}</Title>
          <Text type="secondary">
            Real-time middleware observability and debugging
          </Text>
        </div>
        <Space>
          <Select
            value={timeRange}
            style={{ width: 120 }}
            onChange={setTimeRange}
            options={[
              { label: "Last 1h", value: 1 },
              { label: "Last 6h", value: 6 },
              { label: "Last 24h", value: 24 },
              { label: "Last 7d", value: 168 },
            ]}
          />
          <Button
            icon={<ReloadOutlined />}
            onClick={() => {
              refetchOverview();
              refetchTraces();
            }}
          >
            Refresh
          </Button>
        </Space>
      </Space>

      {overviewLoading ? (
        <Spin size="large" />
      ) : (
        <>
          <Row gutter={16} style={{ marginBottom: 24 }}>
            <Col span={6}>
              <Card>
                <Statistic
                  title="Total Requests"
                  value={overview?.request_stats.total_requests || 0}
                  prefix={<CheckCircleOutlined />}
                  valueStyle={{ color: "#3f8600" }}
                />
              </Card>
            </Col>
            <Col span={6}>
              <Card>
                <Statistic
                  title="Success Rate"
                  value={
                    overview?.request_stats.total_requests
                      ? (
                          (overview.request_stats.success_requests /
                            overview.request_stats.total_requests) *
                          100
                        ).toFixed(1)
                      : 0
                  }
                  suffix="%"
                  valueStyle={{ color: "#3f8600" }}
                />
              </Card>
            </Col>
            <Col span={6}>
              <Card>
                <Statistic
                  title="Avg Latency"
                  value={overview?.request_stats.avg_latency_ms || 0}
                  suffix="ms"
                  precision={2}
                  valueStyle={{ color: "#1890ff" }}
                />
              </Card>
            </Col>
            <Col span={6}>
              <Card>
                <Statistic
                  title="Policy Violations"
                  value={overview?.policy_stats.policy_violations || 0}
                  prefix={<WarningOutlined />}
                  valueStyle={{
                    color: overview?.policy_stats.policy_violations
                      ? "#cf1322"
                      : "#3f8600",
                  }}
                />
              </Card>
            </Col>
          </Row>

          <Tabs defaultActiveKey="requests">
            <TabPane tab="Request Traces" key="requests">
              <Card>
                <Table
                  columns={requestColumns}
                  dataSource={requestTraces}
                  rowKey="request_id"
                  loading={tracesLoading}
                  pagination={{ pageSize: 20 }}
                />
              </Card>
            </TabPane>

            <TabPane tab="Policy Activity" key="policies">
              <Card>
                <Row gutter={16} style={{ marginBottom: 16 }}>
                  <Col span={6}>
                    <Statistic
                      title="Total Evaluations"
                      value={overview?.policy_stats.total_evaluations || 0}
                    />
                  </Col>
                  <Col span={6}>
                    <Statistic
                      title="Allowed"
                      value={overview?.policy_stats.allowed_requests || 0}
                      valueStyle={{ color: "#3f8600" }}
                    />
                  </Col>
                  <Col span={6}>
                    <Statistic
                      title="Denied"
                      value={overview?.policy_stats.denied_requests || 0}
                      valueStyle={{ color: "#cf1322" }}
                    />
                  </Col>
                  <Col span={6}>
                    <Statistic
                      title="Approval Rate"
                      value={
                        overview?.policy_stats.total_evaluations
                          ? (
                              (overview.policy_stats.allowed_requests /
                                overview.policy_stats.total_evaluations) *
                              100
                            ).toFixed(1)
                          : 0
                      }
                      suffix="%"
                    />
                  </Col>
                </Row>
                <Table
                  columns={policyActivityColumns}
                  dataSource={policyActivity}
                  rowKey="request_id"
                  loading={policyLoading}
                  pagination={{ pageSize: 20 }}
                />
              </Card>
            </TabPane>

            <TabPane tab="Customizations" key="customizations">
              <Card>
                <Table
                  columns={customizationColumns}
                  dataSource={customizationComparison}
                  rowKey="customization_id"
                  pagination={false}
                />
              </Card>
            </TabPane>

            <TabPane tab="Active Policies" key="active-policies">
              <Card>
                <Table
                  dataSource={overview?.active_policies}
                  columns={[
                    {
                      title: "Policy Name",
                      dataIndex: "policy_name",
                      key: "policy_name",
                    },
                    {
                      title: "Scope",
                      key: "scope",
                      render: (_: any, record: any) =>
                        record.is_default ? (
                          <Tag color="blue">Default</Tag>
                        ) : (
                          <Tag color="purple">{record.customization_id}</Tag>
                        ),
                    },
                    {
                      title: "Priority",
                      dataIndex: "priority",
                      key: "priority",
                      sorter: (a: any, b: any) => b.priority - a.priority,
                    },
                  ]}
                  rowKey={(record) =>
                    `${record.policy_name}-${
                      record.customization_id || "default"
                    }`
                  }
                  pagination={false}
                />
              </Card>
            </TabPane>

            <TabPane
              tab={
                <Badge count={violations?.length || 0} offset={[10, 0]}>
                  Violations
                </Badge>
              }
              key="violations"
            >
              <Card>
                <Table
                  dataSource={violations}
                  loading={violationsLoading}
                  columns={[
                    {
                      title: "Time",
                      dataIndex: "created_at",
                      key: "created_at",
                      render: (date: string) => new Date(date).toLocaleString(),
                    },
                    {
                      title: "Type",
                      dataIndex: "violation_type",
                      key: "violation_type",
                      render: (type: string) => <Tag color="red">{type}</Tag>,
                    },
                    {
                      title: "Endpoint",
                      dataIndex: "endpoint",
                      key: "endpoint",
                    },
                    {
                      title: "Reason",
                      dataIndex: "violation_reason",
                      key: "violation_reason",
                    },
                    {
                      title: "Client IP",
                      dataIndex: "client_ip",
                      key: "client_ip",
                    },
                  ]}
                  rowKey="id"
                  pagination={{ pageSize: 20 }}
                />
              </Card>
            </TabPane>
          </Tabs>
        </>
      )}

      <Modal
        title={`Middleware Flow: ${selectedRequestId}`}
        open={modalVisible}
        onCancel={() => setModalVisible(false)}
        footer={null}
        width={800}
      >
        {middlewareFlow && (
          <Timeline mode="left">
            {middlewareFlow.middleware_flow?.map((item, index) => (
              <Timeline.Item
                key={index}
                label={new Date(item.timestamp).toLocaleTimeString()}
                color={item.status === "success" ? "green" : "red"}
              >
                <Text strong>{item.stage}</Text>
                <br />
                <Text type="secondary">{item.duration_ms.toFixed(2)} ms</Text>
                <br />
                <Text code>{JSON.stringify(item.details, null, 2)}</Text>
              </Timeline.Item>
            ))}
          </Timeline>
        )}
      </Modal>
    </div>
  );
};

export default TenantDetailPage;
