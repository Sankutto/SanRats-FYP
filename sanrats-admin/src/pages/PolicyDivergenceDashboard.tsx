import React from "react";
import {
  Card,
  Row,
  Col,
  Statistic,
  Progress,
  Table,
  Tag,
  Space,
  Alert,
  Badge,
} from "antd";
import {
  ThunderboltOutlined,
  CheckCircleOutlined,
  WarningOutlined,
  SyncOutlined,
} from "@ant-design/icons";
import { useQuery } from "@tanstack/react-query";
import { policyAPI, Policy } from "../services/policyAPI";

export default function PolicyDivergenceDashboard() {
  const { data: policies, isLoading } = useQuery({
    queryKey: ["policies-divergence"],
    queryFn: () => policyAPI.list(),
  });

  const shadowPolicies = policies?.filter((p) => p.is_shadow) || [];
  const totalEvaluations = shadowPolicies.reduce(
    (sum, p) => sum + p.evaluation_count,
    0
  );
  const avgDivergence =
    shadowPolicies.length > 0
      ? shadowPolicies.reduce((sum, p) => sum + p.decision_divergence, 0) /
        shadowPolicies.length
      : 0;

  const highDivergencePolicies = shadowPolicies.filter(
    (p) => p.decision_divergence > 0.1
  );

  const columns = [
    {
      title: "Policy Name",
      dataIndex: "name",
      key: "name",
      width: "20%",
      render: (text: string, record: Policy) => (
        <Space direction="vertical" size={0}>
          <strong>{text}</strong>
          <small style={{ color: "#666" }}>v{record.version}</small>
        </Space>
      ),
    },
    {
      title: "Status",
      key: "status",
      width: "12%",
      render: (_: any, record: Policy) => (
        <Space direction="vertical" size={4}>
          {record.is_shadow && (
            <Tag color="purple" icon={<ThunderboltOutlined />}>
              SHADOW
            </Tag>
          )}
          {record.is_active && (
            <Tag color="green" icon={<CheckCircleOutlined />}>
              ACTIVE
            </Tag>
          )}
        </Space>
      ),
    },
    {
      title: "Evaluations",
      dataIndex: "evaluation_count",
      key: "evaluation_count",
      width: "12%",
      render: (count: number) => <Badge count={count} overflowCount={9999} />,
    },
    {
      title: "Divergence Rate",
      dataIndex: "decision_divergence",
      key: "decision_divergence",
      width: "15%",
      render: (divergence: number) => {
        const percentage = (divergence * 100).toFixed(2);
        const status =
          divergence > 0.1
            ? "exception"
            : divergence > 0.01
            ? "active"
            : "success";
        return (
          <Space direction="vertical" size={0} style={{ width: "100%" }}>
            <Progress
              percent={parseFloat(percentage)}
              size="small"
              status={status}
            />
            <Tag
              color={
                divergence > 0.1
                  ? "error"
                  : divergence > 0.01
                  ? "warning"
                  : "success"
              }
            >
              {percentage}%
            </Tag>
          </Space>
        );
      },
    },
    {
      title: "Rollout",
      dataIndex: "rollout_percentage",
      key: "rollout_percentage",
      width: "12%",
      render: (percentage: number) => (
        <Progress
          percent={percentage}
          size="small"
          status={percentage === 100 ? "success" : "active"}
        />
      ),
    },
    {
      title: "Recommendation",
      key: "recommendation",
      width: "20%",
      render: (_: any, record: Policy) => {
        const divergence = record.decision_divergence;
        if (divergence > 0.1) {
          return (
            <Tag color="error" icon={<WarningOutlined />}>
              HIGH RISK - Review Required
            </Tag>
          );
        } else if (divergence > 0.01) {
          return (
            <Tag color="warning" icon={<WarningOutlined />}>
              MEDIUM RISK - Monitor
            </Tag>
          );
        } else if (record.evaluation_count > 1000) {
          return (
            <Tag color="success" icon={<CheckCircleOutlined />}>
              SAFE - Ready for Rollout
            </Tag>
          );
        } else {
          return (
            <Tag color="processing" icon={<SyncOutlined />}>
              Needs More Data
            </Tag>
          );
        }
      },
    },
  ];

  return (
    <div style={{ padding: "24px" }}>
      <Space direction="vertical" size="large" style={{ width: "100%" }}>
        <Card title="Shadow Mode Policy Monitoring">
          <Row gutter={[16, 16]}>
            <Col span={6}>
              <Statistic
                title="Active Shadow Policies"
                value={shadowPolicies.length}
                prefix={<ThunderboltOutlined />}
                valueStyle={{ color: "#722ed1" }}
              />
            </Col>
            <Col span={6}>
              <Statistic
                title="Total Evaluations"
                value={totalEvaluations}
                prefix={<SyncOutlined />}
                valueStyle={{ color: "#1890ff" }}
              />
            </Col>
            <Col span={6}>
              <Statistic
                title="Avg Divergence Rate"
                value={(avgDivergence * 100).toFixed(2)}
                suffix="%"
                prefix={<WarningOutlined />}
                valueStyle={{
                  color: avgDivergence > 0.1 ? "#cf1322" : "#3f8600",
                }}
              />
            </Col>
            <Col span={6}>
              <Statistic
                title="High Risk Policies"
                value={highDivergencePolicies.length}
                prefix={<WarningOutlined />}
                valueStyle={{
                  color:
                    highDivergencePolicies.length > 0 ? "#cf1322" : "#3f8600",
                }}
              />
            </Col>
          </Row>
        </Card>

        {highDivergencePolicies.length > 0 && (
          <Alert
            message="High Divergence Detected"
            description={`${highDivergencePolicies.length} shadow ${
              highDivergencePolicies.length === 1
                ? "policy has"
                : "policies have"
            } divergence rates above 10%. Review these policies before increasing rollout.`}
            type="warning"
            showIcon
            icon={<WarningOutlined />}
          />
        )}

        <Card title="Shadow Policy Details">
          <Table
            columns={columns}
            dataSource={shadowPolicies}
            loading={isLoading}
            rowKey="id"
            pagination={{ pageSize: 10 }}
          />
        </Card>

        <Card title="Understanding Divergence Rates">
          <Space direction="vertical" size="middle" style={{ width: "100%" }}>
            <div>
              <h4>
                <Tag color="success">Low Divergence ({"<"}1%)</Tag>
              </h4>
              <p>
                The shadow policy produces nearly identical results to the
                active policy. This indicates the policy is behaving as expected
                and is safe for gradual rollout.
              </p>
            </div>
            <div>
              <h4>
                <Tag color="warning">Medium Divergence (1-10%)</Tag>
              </h4>
              <p>
                Some differences detected between shadow and active policies.
                Monitor closely and review specific divergent cases before
                proceeding with rollout.
              </p>
            </div>
            <div>
              <h4>
                <Tag color="error">High Divergence ({">"}10%)</Tag>
              </h4>
              <p>
                Significant differences detected. The policy may have bugs or
                unintended behavior. Review and fix the policy before
                activating.
              </p>
            </div>
            <div>
              <h4>Recommended Workflow:</h4>
              <ol>
                <li>Enable shadow mode (0% rollout) to collect data</li>
                <li>Monitor divergence rates for at least 1000 evaluations</li>
                <li>If divergence {"<"} 1%, proceed with 10% rollout</li>
                <li>Gradually increase to 50%, then 100% if stable</li>
                <li>
                  If divergence increases, pause and investigate before
                  proceeding
                </li>
              </ol>
            </div>
          </Space>
        </Card>
      </Space>
    </div>
  );
}
