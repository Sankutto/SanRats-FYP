import React, { useState } from "react";
import {
  Table,
  Button,
  Tag,
  Space,
  Card,
  Select,
  Tooltip,
  Modal,
  message,
  Progress,
  Slider,
  Switch,
  Descriptions,
  Badge,
  Popconfirm,
} from "antd";
import {
  PlayCircleOutlined,
  PauseCircleOutlined,
  EyeOutlined,
  ThunderboltOutlined,
  CheckCircleOutlined,
  CloseCircleOutlined,
  SyncOutlined,
} from "@ant-design/icons";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { policyAPI, Policy } from "../services/policyAPI";

const { Option } = Select;

export default function GeneratedPoliciesPage() {
  const queryClient = useQueryClient();
  const [statusFilter, setStatusFilter] = useState<string>("all");
  const [selectedPolicy, setSelectedPolicy] = useState<Policy | null>(null);
  const [isDetailModalVisible, setIsDetailModalVisible] = useState(false);
  const [isRolloutModalVisible, setIsRolloutModalVisible] = useState(false);
  const [rolloutPercentage, setRolloutPercentage] = useState(0);

  const { data: policies, isLoading } = useQuery({
    queryKey: ["generated-policies"],
    queryFn: () => policyAPI.list(),
  });

  const activateMutation = useMutation({
    mutationFn: (id: string) => policyAPI.activate(id),
    onSuccess: () => {
      message.success("Policy activated successfully");
      queryClient.invalidateQueries({ queryKey: ["generated-policies"] });
    },
    onError: () => {
      message.error("Failed to activate policy");
    },
  });

  const deactivateMutation = useMutation({
    mutationFn: (id: string) => policyAPI.deactivate(id),
    onSuccess: () => {
      message.success("Policy deactivated successfully");
      queryClient.invalidateQueries({ queryKey: ["generated-policies"] });
    },
    onError: () => {
      message.error("Failed to deactivate policy");
    },
  });

  const shadowModeMutation = useMutation({
    mutationFn: ({ id, enable }: { id: string; enable: boolean }) =>
      policyAPI.enableShadow(id, enable),
    onSuccess: (_, variables) => {
      message.success(
        `Shadow mode ${variables.enable ? "enabled" : "disabled"} successfully`
      );
      queryClient.invalidateQueries({ queryKey: ["generated-policies"] });
    },
    onError: () => {
      message.error("Failed to update shadow mode");
    },
  });

  const rolloutMutation = useMutation({
    mutationFn: ({ id, percentage }: { id: string; percentage: number }) =>
      policyAPI.updateRollout(id, percentage),
    onSuccess: () => {
      message.success("Rollout percentage updated successfully");
      queryClient.invalidateQueries({ queryKey: ["generated-policies"] });
      setIsRolloutModalVisible(false);
    },
    onError: () => {
      message.error("Failed to update rollout percentage");
    },
  });

  const filteredPolicies = policies?.filter((policy) => {
    if (statusFilter === "all") return true;
    if (statusFilter === "active") return policy.is_active;
    if (statusFilter === "shadow") return policy.is_shadow;
    if (statusFilter === "approved")
      return policy.approval_status === "approved";
    return true;
  });

  const handleViewDetails = (policy: Policy) => {
    setSelectedPolicy(policy);
    setIsDetailModalVisible(true);
  };

  const handleRolloutChange = (policy: Policy) => {
    setSelectedPolicy(policy);
    setRolloutPercentage(policy.rollout_percentage);
    setIsRolloutModalVisible(true);
  };

  const handleSubmitRollout = () => {
    if (selectedPolicy) {
      rolloutMutation.mutate({
        id: selectedPolicy.id,
        percentage: rolloutPercentage,
      });
    }
  };

  const columns = [
    {
      title: "Policy Name",
      dataIndex: "name",
      key: "name",
      width: "18%",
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
          {record.is_active ? (
            <Tag color="green" icon={<CheckCircleOutlined />}>
              ACTIVE
            </Tag>
          ) : (
            <Tag color="default">INACTIVE</Tag>
          )}
          {record.is_shadow && (
            <Tag color="purple" icon={<ThunderboltOutlined />}>
              SHADOW
            </Tag>
          )}
        </Space>
      ),
    },
    {
      title: "Approval",
      dataIndex: "approval_status",
      key: "approval_status",
      width: "10%",
      render: (status: string) => {
        const colors: Record<string, string> = {
          draft: "default",
          pending: "processing",
          approved: "success",
          rejected: "error",
        };
        return <Tag color={colors[status]}>{status.toUpperCase()}</Tag>;
      },
    },
    {
      title: "Rollout",
      dataIndex: "rollout_percentage",
      key: "rollout_percentage",
      width: "15%",
      render: (percentage: number, record: Policy) => (
        <Space direction="vertical" size={0} style={{ width: "100%" }}>
          <Progress
            percent={percentage}
            size="small"
            status={percentage === 100 ? "success" : "active"}
          />
          <small style={{ color: "#666" }}>
            {percentage === 0 && "Not Started"}
            {percentage > 0 && percentage < 100 && "In Progress"}
            {percentage === 100 && "Full Rollout"}
          </small>
        </Space>
      ),
    },
    {
      title: "Evaluations",
      dataIndex: "evaluation_count",
      key: "evaluation_count",
      width: "10%",
      render: (count: number) => <Badge count={count} overflowCount={9999} />,
    },
    {
      title: "Divergence",
      dataIndex: "decision_divergence",
      key: "decision_divergence",
      width: "10%",
      render: (divergence: number) => {
        const percentage = (divergence * 100).toFixed(2);
        const color =
          divergence > 0.1
            ? "error"
            : divergence > 0.01
            ? "warning"
            : "success";
        return <Tag color={color}>{percentage}%</Tag>;
      },
    },
    {
      title: "Actions",
      key: "actions",
      width: "15%",
      render: (_: any, record: Policy) => (
        <Space size="small" wrap>
          <Tooltip title="View Details">
            <Button
              type="link"
              size="small"
              icon={<EyeOutlined />}
              onClick={() => handleViewDetails(record)}
            />
          </Tooltip>
          {record.approval_status === "approved" && (
            <>
              {!record.is_active ? (
                <Tooltip title="Activate Policy">
                  <Popconfirm
                    title="Activate this policy?"
                    description="This will make the policy active in production."
                    onConfirm={() => activateMutation.mutate(record.id)}
                  >
                    <Button
                      type="link"
                      size="small"
                      icon={<PlayCircleOutlined />}
                    />
                  </Popconfirm>
                </Tooltip>
              ) : (
                <Tooltip title="Deactivate Policy">
                  <Popconfirm
                    title="Deactivate this policy?"
                    description="This will stop the policy from being evaluated."
                    onConfirm={() => deactivateMutation.mutate(record.id)}
                  >
                    <Button
                      type="link"
                      size="small"
                      danger
                      icon={<PauseCircleOutlined />}
                    />
                  </Popconfirm>
                </Tooltip>
              )}
              <Tooltip title="Manage Rollout">
                <Button
                  type="link"
                  size="small"
                  icon={<SyncOutlined />}
                  onClick={() => handleRolloutChange(record)}
                />
              </Tooltip>
            </>
          )}
        </Space>
      ),
    },
  ];

  return (
    <div style={{ padding: "24px" }}>
      <Card
        title={
          <Space>
            <ThunderboltOutlined />
            <span>Generated Policies</span>
          </Space>
        }
        extra={
          <Space>
            <span>Filter:</span>
            <Select
              value={statusFilter}
              onChange={setStatusFilter}
              style={{ width: 150 }}
            >
              <Option value="all">All Policies</Option>
              <Option value="active">Active Only</Option>
              <Option value="shadow">Shadow Mode</Option>
              <Option value="approved">Approved Only</Option>
            </Select>
          </Space>
        }
      >
        <Table
          columns={columns}
          dataSource={filteredPolicies}
          loading={isLoading}
          rowKey="id"
          pagination={{ pageSize: 10 }}
        />
      </Card>

      {/* Policy Detail Modal */}
      <Modal
        title={`Policy Details: ${selectedPolicy?.name}`}
        open={isDetailModalVisible}
        onCancel={() => setIsDetailModalVisible(false)}
        footer={[
          <Button key="close" onClick={() => setIsDetailModalVisible(false)}>
            Close
          </Button>,
        ]}
        width={800}
      >
        {selectedPolicy && (
          <Descriptions bordered column={2}>
            <Descriptions.Item label="Name" span={2}>
              {selectedPolicy.name}
            </Descriptions.Item>
            <Descriptions.Item label="Version">
              {selectedPolicy.version}
            </Descriptions.Item>
            <Descriptions.Item label="Author">
              {selectedPolicy.author}
            </Descriptions.Item>
            <Descriptions.Item label="Status">
              {selectedPolicy.is_active ? (
                <Tag color="green">ACTIVE</Tag>
              ) : (
                <Tag>INACTIVE</Tag>
              )}
            </Descriptions.Item>
            <Descriptions.Item label="Shadow Mode">
              <Switch
                checked={selectedPolicy.is_shadow}
                onChange={(checked) =>
                  shadowModeMutation.mutate({
                    id: selectedPolicy.id,
                    enable: checked,
                  })
                }
              />
            </Descriptions.Item>
            <Descriptions.Item label="Approval Status" span={2}>
              <Tag
                color={
                  selectedPolicy.approval_status === "approved"
                    ? "success"
                    : selectedPolicy.approval_status === "pending"
                    ? "processing"
                    : "default"
                }
              >
                {selectedPolicy.approval_status.toUpperCase()}
              </Tag>
            </Descriptions.Item>
            <Descriptions.Item label="Rollout Percentage" span={2}>
              <Progress
                percent={selectedPolicy.rollout_percentage}
                status={
                  selectedPolicy.rollout_percentage === 100
                    ? "success"
                    : "active"
                }
              />
            </Descriptions.Item>
            <Descriptions.Item label="Evaluations">
              {selectedPolicy.evaluation_count}
            </Descriptions.Item>
            <Descriptions.Item label="Divergence Rate">
              {(selectedPolicy.decision_divergence * 100).toFixed(2)}%
            </Descriptions.Item>
            <Descriptions.Item label="Changelog" span={2}>
              {selectedPolicy.changelog}
            </Descriptions.Item>
            <Descriptions.Item label="Rego Content" span={2}>
              <pre
                style={{
                  background: "#f5f5f5",
                  padding: "12px",
                  borderRadius: "4px",
                  maxHeight: "300px",
                  overflow: "auto",
                }}
              >
                {selectedPolicy.rego_content}
              </pre>
            </Descriptions.Item>
          </Descriptions>
        )}
      </Modal>

      {/* Rollout Management Modal */}
      <Modal
        title="Manage Rollout Percentage"
        open={isRolloutModalVisible}
        onOk={handleSubmitRollout}
        onCancel={() => setIsRolloutModalVisible(false)}
        okText="Update Rollout"
      >
        {selectedPolicy && (
          <Space direction="vertical" style={{ width: "100%" }} size="large">
            <div>
              <p>
                <strong>Policy:</strong> {selectedPolicy.name}
              </p>
              <p>
                <strong>Current Rollout:</strong>{" "}
                {selectedPolicy.rollout_percentage}%
              </p>
            </div>
            <div>
              <p>
                <strong>New Rollout Percentage:</strong>
              </p>
              <Slider
                min={0}
                max={100}
                step={10}
                value={rolloutPercentage}
                onChange={setRolloutPercentage}
                marks={{
                  0: "0% (Shadow)",
                  10: "10%",
                  50: "50%",
                  100: "100% (Full)",
                }}
              />
              <div style={{ textAlign: "center", marginTop: "16px" }}>
                <Tag
                  color="blue"
                  style={{ fontSize: "16px", padding: "8px 16px" }}
                >
                  {rolloutPercentage}%
                </Tag>
              </div>
            </div>
            <div
              style={{
                background: "#e6f7ff",
                padding: "12px",
                borderRadius: "4px",
              }}
            >
              <p style={{ margin: 0, fontSize: "12px" }}>
                <strong>Note:</strong> Gradual rollout allows you to test the
                policy on a percentage of traffic before full deployment.
              </p>
            </div>
          </Space>
        )}
      </Modal>
    </div>
  );
}
