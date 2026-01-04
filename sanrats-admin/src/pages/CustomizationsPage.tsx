import React, { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  Table,
  Button,
  Space,
  Tag,
  Typography,
  message,
  Popconfirm,
  Card,
  Input,
  Select,
  Row,
  Col,
  Tooltip,
} from "antd";
import {
  PlusOutlined,
  EditOutlined,
  DeleteOutlined,
  CheckCircleOutlined,
  CloseCircleOutlined,
  StopOutlined,
  ReloadOutlined,
  SearchOutlined,
} from "@ant-design/icons";
import customizationAPI, { Customization } from "../api/customizationAPI";

const { Title, Text } = Typography;
const { Option } = Select;

const CustomizationsPage: React.FC = () => {
  const navigate = useNavigate();
  const [customizations, setCustomizations] = useState<Customization[]>([]);
  const [filteredCustomizations, setFilteredCustomizations] = useState<
    Customization[]
  >([]);
  const [loading, setLoading] = useState(false);
  const [searchText, setSearchText] = useState("");
  const [statusFilter, setStatusFilter] = useState<string>("all");

  useEffect(() => {
    fetchCustomizations();
  }, []);

  useEffect(() => {
    filterCustomizations();
  }, [customizations, searchText, statusFilter]);

  const fetchCustomizations = async () => {
    setLoading(true);
    try {
      const data = await customizationAPI.getAllCustomizations();
      setCustomizations(data);
    } catch (error: any) {
      message.error(
        error.response?.data?.message || "Failed to fetch customizations"
      );
    } finally {
      setLoading(false);
    }
  };

  const filterCustomizations = () => {
    let filtered = [...customizations];

    // Search filter
    if (searchText) {
      filtered = filtered.filter(
        (c) =>
          c.customization_id.toLowerCase().includes(searchText.toLowerCase()) ||
          c.name.toLowerCase().includes(searchText.toLowerCase()) ||
          c.tenant_id.toLowerCase().includes(searchText.toLowerCase())
      );
    }

    // Status filter
    if (statusFilter !== "all") {
      filtered = filtered.filter((c) => c.status === statusFilter);
    }

    setFilteredCustomizations(filtered);
  };

  const handleApprove = async (customizationId: string) => {
    try {
      await customizationAPI.approveCustomization(customizationId);
      message.success("Customization approved successfully");
      fetchCustomizations();
    } catch (error: any) {
      message.error(
        error.response?.data?.message || "Failed to approve customization"
      );
    }
  };

  const handleReject = async (customizationId: string) => {
    try {
      await customizationAPI.rejectCustomization(customizationId);
      message.success("Customization rejected");
      fetchCustomizations();
    } catch (error: any) {
      message.error(
        error.response?.data?.message || "Failed to reject customization"
      );
    }
  };

  const handleDisable = async (customizationId: string) => {
    try {
      await customizationAPI.disableCustomization(customizationId);
      message.success("Customization disabled");
      fetchCustomizations();
    } catch (error: any) {
      message.error(
        error.response?.data?.message || "Failed to disable customization"
      );
    }
  };

  const handleEnable = async (customizationId: string) => {
    try {
      await customizationAPI.enableCustomization(customizationId);
      message.success("Customization enabled");
      fetchCustomizations();
    } catch (error: any) {
      message.error(
        error.response?.data?.message || "Failed to enable customization"
      );
    }
  };

  const handleDelete = async (customizationId: string) => {
    try {
      await customizationAPI.deleteCustomization(customizationId);
      message.success("Customization deleted successfully");
      fetchCustomizations();
    } catch (error: any) {
      message.error(
        error.response?.data?.message || "Failed to delete customization"
      );
    }
  };

  const getStatusTag = (status: string) => {
    const statusConfig: Record<
      string,
      { color: string; icon: React.ReactNode }
    > = {
      Pending: { color: "orange", icon: <ReloadOutlined /> },
      Approved: { color: "green", icon: <CheckCircleOutlined /> },
      Rejected: { color: "red", icon: <CloseCircleOutlined /> },
      Disabled: { color: "gray", icon: <StopOutlined /> },
    };

    const config = statusConfig[status] || { color: "default", icon: null };
    return (
      <Tag color={config.color} icon={config.icon}>
        {status}
      </Tag>
    );
  };

  const getTypeTag = (type: string) => {
    const typeColors: Record<string, string> = {
      Feature: "blue",
      "Business Logic": "purple",
      Integration: "cyan",
      Workflow: "magenta",
      Security: "gold",
    };

    return <Tag color={typeColors[type] || "default"}>{type}</Tag>;
  };

  const columns = [
    {
      title: "Customization ID",
      dataIndex: "customization_id",
      key: "customization_id",
      width: 150,
      render: (text: string) => (
        <Text strong style={{ fontFamily: "monospace" }}>
          {text}
        </Text>
      ),
    },
    {
      title: "Name",
      dataIndex: "name",
      key: "name",
      width: 200,
    },
    {
      title: "Tenant ID",
      dataIndex: "tenant_id",
      key: "tenant_id",
      width: 150,
      render: (text: string) => (
        <Text style={{ fontFamily: "monospace", fontSize: "12px" }}>
          {text}
        </Text>
      ),
    },
    {
      title: "Type",
      dataIndex: "type",
      key: "type",
      width: 130,
      render: (type: string) => getTypeTag(type),
    },
    {
      title: "Status",
      dataIndex: "status",
      key: "status",
      width: 120,
      render: (status: string) => getStatusTag(status),
    },
    {
      title: "Version",
      dataIndex: "version",
      key: "version",
      width: 80,
      render: (version: string) => (
        <Tag color="blue" style={{ fontFamily: "monospace" }}>
          {version}
        </Tag>
      ),
    },
    {
      title: "Created",
      dataIndex: "created_at",
      key: "created_at",
      width: 110,
      render: (date: string) =>
        date ? new Date(date).toLocaleDateString() : "-",
    },
    {
      title: "Actions",
      key: "actions",
      width: 220,
      fixed: "right" as const,
      render: (_: any, record: Customization) => (
        <Space size="small">
          {record.status === "Pending" && (
            <>
              <Tooltip title="Approve">
                <Button
                  type="primary"
                  size="small"
                  icon={<CheckCircleOutlined />}
                  onClick={() => handleApprove(record.customization_id)}
                  style={{ background: "#52c41a" }}
                >
                  Approve
                </Button>
              </Tooltip>
              <Tooltip title="Reject">
                <Button
                  danger
                  size="small"
                  icon={<CloseCircleOutlined />}
                  onClick={() => handleReject(record.customization_id)}
                >
                  Reject
                </Button>
              </Tooltip>
            </>
          )}
          {record.status === "Approved" && (
            <Tooltip title="Disable">
              <Button
                size="small"
                icon={<StopOutlined />}
                onClick={() => handleDisable(record.customization_id)}
              >
                Disable
              </Button>
            </Tooltip>
          )}
          {record.status === "Disabled" && (
            <Tooltip title="Enable">
              <Button
                type="primary"
                size="small"
                icon={<CheckCircleOutlined />}
                onClick={() => handleEnable(record.customization_id)}
              >
                Enable
              </Button>
            </Tooltip>
          )}
          <Tooltip title="Edit">
            <Button
              size="small"
              icon={<EditOutlined />}
              onClick={() =>
                navigate(`/customizations/${record.customization_id}/edit`)
              }
            />
          </Tooltip>
          <Popconfirm
            title="Are you sure you want to delete this customization?"
            onConfirm={() => handleDelete(record.customization_id)}
            okText="Yes"
            cancelText="No"
          >
            <Tooltip title="Delete">
              <Button danger size="small" icon={<DeleteOutlined />} />
            </Tooltip>
          </Popconfirm>
        </Space>
      ),
    },
  ];

  const summaryStats = {
    total: customizations.length,
    pending: customizations.filter((c) => c.status === "Pending").length,
    approved: customizations.filter((c) => c.status === "Approved").length,
    rejected: customizations.filter((c) => c.status === "Rejected").length,
    disabled: customizations.filter((c) => c.status === "Disabled").length,
  };

  return (
    <div>
      <div
        style={{
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          marginBottom: 24,
        }}
      >
        <div>
          <Title level={2} style={{ margin: 0 }}>
            Customizations
          </Title>
          <Text type="secondary">
            Manage tenant-specific customizations and approvals
          </Text>
        </div>
        <Button
          type="primary"
          size="large"
          icon={<PlusOutlined />}
          onClick={() => navigate("/customizations/create")}
        >
          Create Customization
        </Button>
      </div>

      {/* Summary Cards */}
      <Row gutter={16} style={{ marginBottom: 24 }}>
        <Col span={4}>
          <Card>
            <div style={{ textAlign: "center" }}>
              <Text type="secondary">Total</Text>
              <Title level={2} style={{ margin: "8px 0" }}>
                {summaryStats.total}
              </Title>
            </div>
          </Card>
        </Col>
        <Col span={5}>
          <Card>
            <div style={{ textAlign: "center" }}>
              <Text type="secondary">Pending Approval</Text>
              <Title level={2} style={{ margin: "8px 0", color: "#fa8c16" }}>
                {summaryStats.pending}
              </Title>
            </div>
          </Card>
        </Col>
        <Col span={5}>
          <Card>
            <div style={{ textAlign: "center" }}>
              <Text type="secondary">Approved</Text>
              <Title level={2} style={{ margin: "8px 0", color: "#52c41a" }}>
                {summaryStats.approved}
              </Title>
            </div>
          </Card>
        </Col>
        <Col span={5}>
          <Card>
            <div style={{ textAlign: "center" }}>
              <Text type="secondary">Disabled</Text>
              <Title level={2} style={{ margin: "8px 0", color: "#8c8c8c" }}>
                {summaryStats.disabled}
              </Title>
            </div>
          </Card>
        </Col>
        <Col span={5}>
          <Card>
            <div style={{ textAlign: "center" }}>
              <Text type="secondary">Rejected</Text>
              <Title level={2} style={{ margin: "8px 0", color: "#ff4d4f" }}>
                {summaryStats.rejected}
              </Title>
            </div>
          </Card>
        </Col>
      </Row>

      {/* Filters */}
      <Card style={{ marginBottom: 16 }}>
        <Row gutter={16}>
          <Col span={12}>
            <Input
              placeholder="Search by ID, name, or tenant..."
              prefix={<SearchOutlined />}
              value={searchText}
              onChange={(e) => setSearchText(e.target.value)}
              allowClear
            />
          </Col>
          <Col span={6}>
            <Select
              style={{ width: "100%" }}
              placeholder="Filter by status"
              value={statusFilter}
              onChange={setStatusFilter}
            >
              <Option value="all">All Statuses</Option>
              <Option value="Pending">Pending</Option>
              <Option value="Approved">Approved</Option>
              <Option value="Rejected">Rejected</Option>
              <Option value="Disabled">Disabled</Option>
            </Select>
          </Col>
          <Col span={6}>
            <Button
              icon={<ReloadOutlined />}
              onClick={fetchCustomizations}
              style={{ width: "100%" }}
            >
              Refresh
            </Button>
          </Col>
        </Row>
      </Card>

      {/* Table */}
      <Card>
        <Table
          columns={columns}
          dataSource={filteredCustomizations}
          rowKey="customization_id"
          loading={loading}
          pagination={{
            pageSize: 10,
            showSizeChanger: true,
            showTotal: (total) => `Total ${total} customizations`,
          }}
          scroll={{ x: 1400 }}
        />
      </Card>
    </div>
  );
};

export default CustomizationsPage;
