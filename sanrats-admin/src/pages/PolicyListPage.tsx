import React from "react";
import { Table, Button, Tag, Space, Popconfirm, message } from "antd";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { policyAPI, Policy } from "../services/policyAPI";

export default function PolicyListPage() {
  const queryClient = useQueryClient();

  const { data: policies, isLoading } = useQuery({
    queryKey: ["policies"],
    queryFn: () => policyAPI.list(),
  });

  const activateMutation = useMutation({
    mutationFn: (id: string) => policyAPI.activate(id),
    onSuccess: () => {
      message.success("Policy activated successfully");
      queryClient.invalidateQueries({ queryKey: ["policies"] });
    },
    onError: () => {
      message.error("Failed to activate policy");
    },
  });

  const columns = [
    {
      title: "Name",
      dataIndex: "name",
      key: "name",
    },
    {
      title: "Type",
      dataIndex: "policy_type",
      key: "policy_type",
      render: (type: string) => (
        <Tag color="blue">{type.replace("_", " ").toUpperCase()}</Tag>
      ),
    },
    {
      title: "Version",
      dataIndex: "version",
      key: "version",
    },
    {
      title: "Status",
      dataIndex: "approval_status",
      key: "approval_status",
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
      title: "Active",
      dataIndex: "is_active",
      key: "is_active",
      render: (active: boolean) => (
        <Tag color={active ? "green" : "default"}>{active ? "YES" : "NO"}</Tag>
      ),
    },
    {
      title: "Rollout",
      dataIndex: "rollout_percentage",
      key: "rollout_percentage",
      render: (pct: number) => `${pct}%`,
    },
    {
      title: "Actions",
      key: "actions",
      render: (_, record: Policy) => (
        <Space>
          {!record.is_active && record.approval_status === "approved" && (
            <Popconfirm
              title="Activate this policy?"
              onConfirm={() => activateMutation.mutate(record.id)}
            >
              <Button type="primary" size="small">
                Activate
              </Button>
            </Popconfirm>
          )}
          <Button size="small">View</Button>
        </Space>
      ),
    },
  ];

  return (
    <div>
      <div
        style={{
          marginBottom: 16,
          display: "flex",
          justifyContent: "space-between",
        }}
      >
        <h1>Policy Management</h1>
        <Button type="primary" href="/policies/create">
          Create New Policy
        </Button>
      </div>
      <Table
        columns={columns}
        dataSource={policies}
        loading={isLoading}
        rowKey="id"
        pagination={{ pageSize: 10 }}
      />
    </div>
  );
}
