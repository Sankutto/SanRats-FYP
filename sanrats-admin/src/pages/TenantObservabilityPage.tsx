import React, { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import {
  Card,
  Table,
  Tag,
  Space,
  Button,
  Select,
  Input,
  Row,
  Col,
  Statistic,
  Spin,
  message,
  Typography,
  Tooltip,
} from "antd";
import {
  ReloadOutlined,
  EyeOutlined,
  WarningOutlined,
  CheckCircleOutlined,
  ClockCircleOutlined,
} from "@ant-design/icons";
import { useNavigate } from "react-router-dom";
import {
  tenantObservabilityAPI,
  TenantListItem,
} from "../services/tenantObservabilityAPI";

const { Title, Text } = Typography;
const { Search } = Input;

const TenantObservabilityPage: React.FC = () => {
  const navigate = useNavigate();
  const [timeRange, setTimeRange] = useState<number>(24);
  const [searchText, setSearchText] = useState<string>("");

  const {
    data: tenants,
    isLoading,
    refetch,
  } = useQuery({
    queryKey: ["tenants-observability", timeRange],
    queryFn: () => tenantObservabilityAPI.getTenantsList(timeRange),
  });

  const filteredTenants = tenants?.filter(
    (tenant) =>
      tenant.tenant_id.toLowerCase().includes(searchText.toLowerCase()) ||
      tenant.tenant_name.toLowerCase().includes(searchText.toLowerCase())
  );

  // Calculate summary statistics
  const totalRequests =
    tenants?.reduce((sum, t) => sum + t.request_count, 0) || 0;
  const totalErrors = tenants?.reduce((sum, t) => sum + t.error_count, 0) || 0;
  const totalViolations =
    tenants?.reduce((sum, t) => sum + t.violation_count, 0) || 0;
  const activeTenants = tenants?.filter((t) => t.request_count > 0).length || 0;

  const columns = [
    {
      title: "Tenant ID",
      dataIndex: "tenant_id",
      key: "tenant_id",
      render: (text: string, record: TenantListItem) => (
        <Space direction="vertical" size={0}>
          <Text strong>{text}</Text>
          <Text type="secondary" style={{ fontSize: "12px" }}>
            {record.tenant_name}
          </Text>
        </Space>
      ),
    },
    {
      title: "Requests",
      dataIndex: "request_count",
      key: "request_count",
      sorter: (a: TenantListItem, b: TenantListItem) =>
        a.request_count - b.request_count,
      render: (count: number) => (
        <Tag color={count > 1000 ? "blue" : count > 100 ? "cyan" : "default"}>
          {count.toLocaleString()}
        </Tag>
      ),
    },
    {
      title: "Customizations",
      dataIndex: "customization_count",
      key: "customization_count",
      sorter: (a: TenantListItem, b: TenantListItem) =>
        a.customization_count - b.customization_count,
      render: (count: number) => count || "—",
    },
    {
      title: "Active Policies",
      dataIndex: "active_policies_count",
      key: "active_policies_count",
      sorter: (a: TenantListItem, b: TenantListItem) =>
        a.active_policies_count - b.active_policies_count,
      render: (count: number) => count || "—",
    },
    {
      title: "Errors",
      dataIndex: "error_count",
      key: "error_count",
      sorter: (a: TenantListItem, b: TenantListItem) =>
        a.error_count - b.error_count,
      render: (count: number) =>
        count > 0 ? (
          <Tag color="error" icon={<WarningOutlined />}>
            {count}
          </Tag>
        ) : (
          <Tag color="success" icon={<CheckCircleOutlined />}>
            0
          </Tag>
        ),
    },
    {
      title: "Violations",
      dataIndex: "violation_count",
      key: "violation_count",
      sorter: (a: TenantListItem, b: TenantListItem) =>
        a.violation_count - b.violation_count,
      render: (count: number) =>
        count > 0 ? (
          <Tag color="red">{count}</Tag>
        ) : (
          <Tag color="default">0</Tag>
        ),
    },
    {
      title: "Last Activity",
      dataIndex: "last_activity",
      key: "last_activity",
      render: (date: string) => {
        if (!date) return <Text type="secondary">Never</Text>;
        const activityDate = new Date(date);
        const now = new Date();
        const diffMinutes = Math.floor(
          (now.getTime() - activityDate.getTime()) / 60000
        );

        let text = "";
        let color = "default";

        if (diffMinutes < 5) {
          text = "Just now";
          color = "success";
        } else if (diffMinutes < 60) {
          text = `${diffMinutes}m ago`;
          color = "processing";
        } else if (diffMinutes < 1440) {
          text = `${Math.floor(diffMinutes / 60)}h ago`;
          color = "default";
        } else {
          text = `${Math.floor(diffMinutes / 1440)}d ago`;
          color = "default";
        }

        return (
          <Tooltip title={activityDate.toLocaleString()}>
            <Tag color={color} icon={<ClockCircleOutlined />}>
              {text}
            </Tag>
          </Tooltip>
        );
      },
    },
    {
      title: "Actions",
      key: "actions",
      render: (_: any, record: TenantListItem) => (
        <Button
          type="primary"
          size="small"
          icon={<EyeOutlined />}
          onClick={() => navigate(`/observability/tenants/${record.tenant_id}`)}
        >
          View Details
        </Button>
      ),
    },
  ];

  return (
    <div style={{ padding: "24px" }}>
      <div style={{ marginBottom: "24px" }}>
        <Title level={2}>Tenant Observability</Title>
        <Text type="secondary">
          Monitor tenant activity, middleware flow, customizations, and policy
          enforcement
        </Text>
      </div>

      <Row gutter={16} style={{ marginBottom: "24px" }}>
        <Col span={6}>
          <Card>
            <Statistic
              title="Total Requests"
              value={totalRequests}
              valueStyle={{ color: "#3f8600" }}
            />
          </Card>
        </Col>
        <Col span={6}>
          <Card>
            <Statistic
              title="Active Tenants"
              value={activeTenants}
              suffix={`/ ${tenants?.length || 0}`}
              valueStyle={{ color: "#1890ff" }}
            />
          </Card>
        </Col>
        <Col span={6}>
          <Card>
            <Statistic
              title="Total Errors"
              value={totalErrors}
              valueStyle={{ color: totalErrors > 0 ? "#cf1322" : "#3f8600" }}
            />
          </Card>
        </Col>
        <Col span={6}>
          <Card>
            <Statistic
              title="Policy Violations"
              value={totalViolations}
              valueStyle={{
                color: totalViolations > 0 ? "#cf1322" : "#3f8600",
              }}
            />
          </Card>
        </Col>
      </Row>

      <Card>
        <Space
          style={{
            marginBottom: 16,
            width: "100%",
            justifyContent: "space-between",
          }}
        >
          <Space>
            <Search
              placeholder="Search by tenant ID or name"
              allowClear
              style={{ width: 300 }}
              onChange={(e) => setSearchText(e.target.value)}
            />
            <Select
              value={timeRange}
              style={{ width: 120 }}
              onChange={setTimeRange}
              options={[
                { label: "Last 1h", value: 1 },
                { label: "Last 6h", value: 6 },
                { label: "Last 24h", value: 24 },
                { label: "Last 7d", value: 168 },
                { label: "Last 30d", value: 720 },
              ]}
            />
          </Space>
          <Button icon={<ReloadOutlined />} onClick={() => refetch()}>
            Refresh
          </Button>
        </Space>

        <Table
          columns={columns}
          dataSource={filteredTenants}
          rowKey="tenant_id"
          loading={isLoading}
          pagination={{
            pageSize: 20,
            showSizeChanger: true,
            showTotal: (total) => `Total ${total} tenants`,
          }}
        />
      </Card>
    </div>
  );
};

export default TenantObservabilityPage;
