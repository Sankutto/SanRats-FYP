import React, { useState } from "react";
import {
  Table,
  Button,
  Tag,
  Space,
  Card,
  Select,
  Input,
  Popconfirm,
  message,
  Tooltip,
} from "antd";
import {
  PlusOutlined,
  EditOutlined,
  DeleteOutlined,
  CopyOutlined,
  EyeOutlined,
} from "@ant-design/icons";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "react-router-dom";
import {
  policyTemplateAPI,
  PolicyTemplate,
} from "../services/policyTemplateAPI";

const { Search } = Input;
const { Option } = Select;

export default function PolicyTemplateListPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [categoryFilter, setCategoryFilter] = useState<string>("all");
  const [searchText, setSearchText] = useState<string>("");

  const { data: templates, isLoading } = useQuery({
    queryKey: ["policy-templates"],
    queryFn: () => policyTemplateAPI.list(),
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => policyTemplateAPI.delete(id),
    onSuccess: () => {
      message.success("Template deleted successfully");
      queryClient.invalidateQueries({ queryKey: ["policy-templates"] });
    },
    onError: () => {
      message.error("Failed to delete template");
    },
  });

  const duplicateMutation = useMutation({
    mutationFn: async (template: PolicyTemplate) => {
      const newTemplate = {
        ...template,
        name: `${template.name} (Copy)`,
      };
      return policyTemplateAPI.create({
        name: newTemplate.name,
        category: newTemplate.category,
        description: newTemplate.description,
        template_content: newTemplate.template_content,
        parameter_schema: newTemplate.parameter_schema,
        example_parameters: newTemplate.example_parameters,
        version: "v1.0.0",
        tags: newTemplate.tags,
      });
    },
    onSuccess: () => {
      message.success("Template duplicated successfully");
      queryClient.invalidateQueries({ queryKey: ["policy-templates"] });
    },
    onError: () => {
      message.error("Failed to duplicate template");
    },
  });

  // Filter templates
  const filteredTemplates = templates?.filter((template) => {
    const matchesCategory =
      categoryFilter === "all" || template.category === categoryFilter;
    const matchesSearch =
      searchText === "" ||
      template.name.toLowerCase().includes(searchText.toLowerCase()) ||
      template.description.toLowerCase().includes(searchText.toLowerCase());
    return matchesCategory && matchesSearch;
  });

  const columns = [
    {
      title: "Template Name",
      dataIndex: "name",
      key: "name",
      width: "20%",
      render: (text: string, record: PolicyTemplate) => (
        <Space direction="vertical" size={0}>
          <strong>{text}</strong>
          {record.is_system_defined && (
            <Tag color="blue" style={{ marginTop: 4 }}>
              System Template
            </Tag>
          )}
        </Space>
      ),
    },
    {
      title: "Category",
      dataIndex: "category",
      key: "category",
      width: "15%",
      render: (category: string) => {
        const colors: Record<string, string> = {
          SECURITY: "red",
          ACCESS_CONTROL: "orange",
          FEATURE_MANAGEMENT: "green",
          BREAKING_CHANGES: "purple",
        };
        return <Tag color={colors[category]}>{category.replace("_", " ")}</Tag>;
      },
    },
    {
      title: "Description",
      dataIndex: "description",
      key: "description",
      ellipsis: true,
      width: "30%",
    },
    {
      title: "Version",
      dataIndex: "version",
      key: "version",
      width: "8%",
    },
    {
      title: "Tags",
      dataIndex: "tags",
      key: "tags",
      width: "15%",
      render: (tags: string[]) =>
        tags?.map((tag) => (
          <Tag key={tag} style={{ marginBottom: 4 }}>
            {tag}
          </Tag>
        )),
    },
    {
      title: "Status",
      dataIndex: "is_active",
      key: "is_active",
      width: "8%",
      render: (active: boolean) => (
        <Tag color={active ? "green" : "default"}>
          {active ? "Active" : "Inactive"}
        </Tag>
      ),
    },
    {
      title: "Actions",
      key: "actions",
      width: "12%",
      render: (_: any, record: PolicyTemplate) => (
        <Space size="small">
          <Tooltip title="View Details">
            <Button
              type="link"
              icon={<EyeOutlined />}
              onClick={() => navigate(`/policy-templates/${record.id}/view`)}
            />
          </Tooltip>
          <Tooltip title="Edit Template">
            <Button
              type="link"
              icon={<EditOutlined />}
              onClick={() => navigate(`/policy-templates/${record.id}/edit`)}
              disabled={record.is_system_defined}
            />
          </Tooltip>
          <Tooltip title="Duplicate Template">
            <Button
              type="link"
              icon={<CopyOutlined />}
              onClick={() => duplicateMutation.mutate(record)}
            />
          </Tooltip>
          {!record.is_system_defined && (
            <Popconfirm
              title="Delete this template?"
              description="This will not affect existing policy bindings."
              onConfirm={() => deleteMutation.mutate(record.id)}
            >
              <Tooltip title="Delete Template">
                <Button type="link" danger icon={<DeleteOutlined />} />
              </Tooltip>
            </Popconfirm>
          )}
        </Space>
      ),
    },
  ];

  return (
    <div>
      <Card
        title={
          <div
            style={{
              display: "flex",
              justifyContent: "space-between",
              alignItems: "center",
            }}
          >
            <h2 style={{ margin: 0 }}>Policy Templates</h2>
            <Button
              type="primary"
              icon={<PlusOutlined />}
              onClick={() => navigate("/policy-templates/create")}
            >
              Create Template
            </Button>
          </div>
        }
        extra={
          <Space>
            <Search
              placeholder="Search templates..."
              onSearch={setSearchText}
              onChange={(e) => setSearchText(e.target.value)}
              style={{ width: 250 }}
              allowClear
            />
            <Select
              value={categoryFilter}
              onChange={setCategoryFilter}
              style={{ width: 200 }}
            >
              <Option value="all">All Categories</Option>
              <Option value="SECURITY">Security</Option>
              <Option value="ACCESS_CONTROL">Access Control</Option>
              <Option value="FEATURE_MANAGEMENT">Feature Management</Option>
              <Option value="BREAKING_CHANGES">Breaking Changes</Option>
            </Select>
          </Space>
        }
      >
        <Table
          columns={columns}
          dataSource={filteredTemplates}
          loading={isLoading}
          rowKey="id"
          pagination={{
            pageSize: 10,
            showSizeChanger: true,
            showTotal: (total) => `Total ${total} templates`,
          }}
        />
      </Card>

      <Card title="Template Usage Statistics" style={{ marginTop: 24 }}>
        <div style={{ color: "#666" }}>
          <p>
            📊 <strong>{templates?.length || 0}</strong> total templates
          </p>
          <p>
            ✅{" "}
            <strong>{templates?.filter((t) => t.is_active).length || 0}</strong>{" "}
            active templates
          </p>
          <p>
            🔧{" "}
            <strong>
              {templates?.filter((t) => t.is_system_defined).length || 0}
            </strong>{" "}
            system-defined templates
          </p>
        </div>
      </Card>
    </div>
  );
}
