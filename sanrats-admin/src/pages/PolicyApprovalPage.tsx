import React, { useState } from "react";
import {
  Table,
  Button,
  Tag,
  Space,
  Card,
  Tabs,
  Modal,
  Input,
  message,
  Descriptions,
  Badge,
  Tooltip,
  Popconfirm,
} from "antd";
import {
  CheckCircleOutlined,
  CloseCircleOutlined,
  ClockCircleOutlined,
  SendOutlined,
  EyeOutlined,
} from "@ant-design/icons";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { policyAPI, Policy } from "../services/policyAPI";

const { TextArea } = Input;

export default function PolicyApprovalPage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useState("pending");
  const [isReviewModalVisible, setIsReviewModalVisible] = useState(false);
  const [selectedPolicy, setSelectedPolicy] = useState<Policy | null>(null);
  const [rejectionReason, setRejectionReason] = useState("");

  const { data: policies, isLoading } = useQuery({
    queryKey: ["policies"],
    queryFn: () => policyAPI.list(),
  });

  const submitMutation = useMutation({
    mutationFn: (id: string) => policyAPI.submit(id),
    onSuccess: () => {
      message.success("Policy submitted for approval");
      queryClient.invalidateQueries({ queryKey: ["policies"] });
    },
    onError: () => {
      message.error("Failed to submit policy");
    },
  });

  const approveMutation = useMutation({
    mutationFn: (id: string) => policyAPI.approve(id),
    onSuccess: () => {
      message.success("Policy approved successfully");
      queryClient.invalidateQueries({ queryKey: ["policies"] });
      setIsReviewModalVisible(false);
    },
    onError: () => {
      message.error("Failed to approve policy");
    },
  });

  const rejectMutation = useMutation({
    mutationFn: ({ id, reason }: { id: string; reason: string }) =>
      policyAPI.reject(id, reason),
    onSuccess: () => {
      message.success("Policy rejected");
      queryClient.invalidateQueries({ queryKey: ["policies"] });
      setIsReviewModalVisible(false);
      setRejectionReason("");
    },
    onError: () => {
      message.error("Failed to reject policy");
    },
  });

  const draftPolicies = policies?.filter((p) => p.approval_status === "draft");
  const pendingPolicies = policies?.filter(
    (p) => p.approval_status === "pending"
  );
  const approvedPolicies = policies?.filter(
    (p) => p.approval_status === "approved"
  );
  const rejectedPolicies = policies?.filter(
    (p) => p.approval_status === "rejected"
  );

  const handleReviewPolicy = (policy: Policy) => {
    setSelectedPolicy(policy);
    setIsReviewModalVisible(true);
  };

  const handleApprove = () => {
    if (selectedPolicy) {
      approveMutation.mutate(selectedPolicy.id);
    }
  };

  const handleReject = () => {
    if (selectedPolicy && rejectionReason.trim()) {
      rejectMutation.mutate({
        id: selectedPolicy.id,
        reason: rejectionReason,
      });
    } else {
      message.warning("Please provide a rejection reason");
    }
  };

  const draftColumns = [
    {
      title: "Policy Name",
      dataIndex: "name",
      key: "name",
      width: "25%",
      render: (text: string, record: Policy) => (
        <Space direction="vertical" size={0}>
          <strong>{text}</strong>
          <small style={{ color: "#666" }}>v{record.version}</small>
        </Space>
      ),
    },
    {
      title: "Author",
      dataIndex: "author",
      key: "author",
      width: "15%",
    },
    {
      title: "Created At",
      dataIndex: "created_at",
      key: "created_at",
      width: "15%",
      render: (date: string) => new Date(date).toLocaleString(),
    },
    {
      title: "Changelog",
      dataIndex: "changelog",
      key: "changelog",
      width: "30%",
      ellipsis: true,
    },
    {
      title: "Actions",
      key: "actions",
      width: "15%",
      render: (_: any, record: Policy) => (
        <Space>
          <Tooltip title="View Details">
            <Button
              type="link"
              size="small"
              icon={<EyeOutlined />}
              onClick={() => handleReviewPolicy(record)}
            />
          </Tooltip>
          <Tooltip title="Submit for Approval">
            <Popconfirm
              title="Submit this policy for approval?"
              onConfirm={() => submitMutation.mutate(record.id)}
            >
              <Button type="primary" size="small" icon={<SendOutlined />}>
                Submit
              </Button>
            </Popconfirm>
          </Tooltip>
        </Space>
      ),
    },
  ];

  const pendingColumns = [
    {
      title: "Policy Name",
      dataIndex: "name",
      key: "name",
      width: "25%",
      render: (text: string, record: Policy) => (
        <Space direction="vertical" size={0}>
          <strong>{text}</strong>
          <small style={{ color: "#666" }}>v{record.version}</small>
        </Space>
      ),
    },
    {
      title: "Author",
      dataIndex: "author",
      key: "author",
      width: "15%",
    },
    {
      title: "Submitted At",
      dataIndex: "updated_at",
      key: "updated_at",
      width: "15%",
      render: (date: string) => new Date(date).toLocaleString(),
    },
    {
      title: "Changelog",
      dataIndex: "changelog",
      key: "changelog",
      width: "30%",
      ellipsis: true,
    },
    {
      title: "Actions",
      key: "actions",
      width: "15%",
      render: (_: any, record: Policy) => (
        <Space>
          <Button
            type="primary"
            size="small"
            icon={<EyeOutlined />}
            onClick={() => handleReviewPolicy(record)}
          >
            Review
          </Button>
        </Space>
      ),
    },
  ];

  const approvedColumns = [
    {
      title: "Policy Name",
      dataIndex: "name",
      key: "name",
      width: "20%",
    },
    {
      title: "Version",
      dataIndex: "version",
      key: "version",
      width: "10%",
    },
    {
      title: "Approved By",
      dataIndex: "approved_by",
      key: "approved_by",
      width: "15%",
    },
    {
      title: "Approved At",
      dataIndex: "approved_at",
      key: "approved_at",
      width: "15%",
      render: (date: string) => new Date(date).toLocaleString(),
    },
    {
      title: "Status",
      key: "status",
      width: "15%",
      render: (_: any, record: Policy) => (
        <Space direction="vertical" size={4}>
          {record.is_active ? (
            <Tag color="green">ACTIVE</Tag>
          ) : (
            <Tag>INACTIVE</Tag>
          )}
          {record.is_shadow && <Tag color="purple">SHADOW</Tag>}
        </Space>
      ),
    },
    {
      title: "Rollout",
      dataIndex: "rollout_percentage",
      key: "rollout_percentage",
      width: "10%",
      render: (percentage: number) => <Badge count={`${percentage}%`} />,
    },
    {
      title: "Actions",
      key: "actions",
      width: "15%",
      render: (_: any, record: Policy) => (
        <Button
          type="link"
          size="small"
          icon={<EyeOutlined />}
          onClick={() => handleReviewPolicy(record)}
        >
          View
        </Button>
      ),
    },
  ];

  const rejectedColumns = [
    {
      title: "Policy Name",
      dataIndex: "name",
      key: "name",
      width: "20%",
    },
    {
      title: "Author",
      dataIndex: "author",
      key: "author",
      width: "15%",
    },
    {
      title: "Rejected By",
      dataIndex: "rejected_by",
      key: "rejected_by",
      width: "15%",
    },
    {
      title: "Rejected At",
      dataIndex: "rejected_at",
      key: "rejected_at",
      width: "15%",
      render: (date: string) => new Date(date).toLocaleString(),
    },
    {
      title: "Reason",
      dataIndex: "rejection_reason",
      key: "rejection_reason",
      width: "25%",
      ellipsis: true,
    },
    {
      title: "Actions",
      key: "actions",
      width: "10%",
      render: (_: any, record: Policy) => (
        <Button
          type="link"
          size="small"
          icon={<EyeOutlined />}
          onClick={() => handleReviewPolicy(record)}
        >
          View
        </Button>
      ),
    },
  ];

  return (
    <div style={{ padding: "24px" }}>
      <Card title="Policy Approval Workflow">
        <Tabs activeKey={activeTab} onChange={setActiveTab}>
          <Tabs.TabPane
            tab={
              <span>
                <ClockCircleOutlined />
                Draft ({draftPolicies?.length || 0})
              </span>
            }
            key="draft"
          >
            <Table
              columns={draftColumns}
              dataSource={draftPolicies}
              loading={isLoading}
              rowKey="id"
              pagination={{ pageSize: 10 }}
            />
          </Tabs.TabPane>

          <Tabs.TabPane
            tab={
              <span>
                <SendOutlined />
                Pending Approval ({pendingPolicies?.length || 0})
              </span>
            }
            key="pending"
          >
            <Table
              columns={pendingColumns}
              dataSource={pendingPolicies}
              loading={isLoading}
              rowKey="id"
              pagination={{ pageSize: 10 }}
            />
          </Tabs.TabPane>

          <Tabs.TabPane
            tab={
              <span>
                <CheckCircleOutlined />
                Approved ({approvedPolicies?.length || 0})
              </span>
            }
            key="approved"
          >
            <Table
              columns={approvedColumns}
              dataSource={approvedPolicies}
              loading={isLoading}
              rowKey="id"
              pagination={{ pageSize: 10 }}
            />
          </Tabs.TabPane>

          <Tabs.TabPane
            tab={
              <span>
                <CloseCircleOutlined />
                Rejected ({rejectedPolicies?.length || 0})
              </span>
            }
            key="rejected"
          >
            <Table
              columns={rejectedColumns}
              dataSource={rejectedPolicies}
              loading={isLoading}
              rowKey="id"
              pagination={{ pageSize: 10 }}
            />
          </Tabs.TabPane>
        </Tabs>
      </Card>

      {/* Policy Review Modal */}
      <Modal
        title={`Review Policy: ${selectedPolicy?.name}`}
        open={isReviewModalVisible}
        onCancel={() => {
          setIsReviewModalVisible(false);
          setRejectionReason("");
        }}
        footer={
          selectedPolicy?.approval_status === "pending"
            ? [
                <Button
                  key="reject"
                  danger
                  icon={<CloseCircleOutlined />}
                  onClick={() => {
                    if (rejectionReason.trim()) {
                      handleReject();
                    } else {
                      message.warning("Please provide a rejection reason");
                    }
                  }}
                >
                  Reject
                </Button>,
                <Button
                  key="approve"
                  type="primary"
                  icon={<CheckCircleOutlined />}
                  onClick={handleApprove}
                >
                  Approve
                </Button>,
              ]
            : [
                <Button
                  key="close"
                  onClick={() => setIsReviewModalVisible(false)}
                >
                  Close
                </Button>,
              ]
        }
        width={900}
      >
        {selectedPolicy && (
          <Space direction="vertical" style={{ width: "100%" }} size="large">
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
                <Tag
                  color={
                    selectedPolicy.approval_status === "approved"
                      ? "success"
                      : selectedPolicy.approval_status === "pending"
                      ? "processing"
                      : selectedPolicy.approval_status === "rejected"
                      ? "error"
                      : "default"
                  }
                >
                  {selectedPolicy.approval_status.toUpperCase()}
                </Tag>
              </Descriptions.Item>
              <Descriptions.Item label="Created At">
                {new Date(selectedPolicy.created_at).toLocaleString()}
              </Descriptions.Item>
              <Descriptions.Item label="Changelog" span={2}>
                {selectedPolicy.changelog}
              </Descriptions.Item>
              {selectedPolicy.approval_status === "rejected" && (
                <Descriptions.Item label="Rejection Reason" span={2}>
                  <Tag color="error">{selectedPolicy.rejection_reason}</Tag>
                </Descriptions.Item>
              )}
            </Descriptions>

            <div>
              <h4>Rego Policy Content:</h4>
              <pre
                style={{
                  background: "#f5f5f5",
                  padding: "16px",
                  borderRadius: "4px",
                  maxHeight: "400px",
                  overflow: "auto",
                  fontSize: "12px",
                }}
              >
                {selectedPolicy.rego_content}
              </pre>
            </div>

            {selectedPolicy.approval_status === "pending" && (
              <div>
                <h4>Rejection Reason (if rejecting):</h4>
                <TextArea
                  rows={4}
                  placeholder="Provide a reason for rejecting this policy..."
                  value={rejectionReason}
                  onChange={(e) => setRejectionReason(e.target.value)}
                />
              </div>
            )}
          </Space>
        )}
      </Modal>
    </div>
  );
}
