import React from "react";
import {
  BrowserRouter as Router,
  Routes,
  Route,
  Navigate,
} from "react-router-dom";
import { Layout, Menu, Typography } from "antd";
import {
  FileTextOutlined,
  DashboardOutlined,
  AppstoreOutlined,
  EyeOutlined,
  ApiOutlined,
  CheckCircleOutlined,
  ThunderboltOutlined,
  LineChartOutlined,
  ExperimentOutlined,
  SettingOutlined,
  LinkOutlined,
} from "@ant-design/icons";
import TenantConfigPage from "./pages/TenantConfigPage";
import TenantConfigCreatePage from "./pages/TenantConfigCreatePage";
import TenantConfigEditPage from "./pages/TenantConfigEditPage";
import TenantDashboard from "./pages/TenantDashboard";
import PolicyTemplateListPage from "./pages/PolicyTemplateListPage";
import PolicyTemplateFormPage from "./pages/PolicyTemplateFormPage";
import TenantPolicyBindingsPage from "./pages/TenantPolicyBindingsPage";
import TenantObservabilityPage from "./pages/TenantObservabilityPage";
import TenantDetailPage from "./pages/TenantDetailPage";
import GeneratedPoliciesPage from "./pages/GeneratedPoliciesPage";
import PolicyApprovalPage from "./pages/PolicyApprovalPage";
import PolicyDivergenceDashboard from "./pages/PolicyDivergenceDashboard";
import ValidationFlowDemo from "./pages/ValidationFlowDemo";
import CustomizationsPage from "./pages/CustomizationsPage";
import CustomizationCreatePage from "./pages/CustomizationCreatePage";
import CustomizationEditPage from "./pages/CustomizationEditPage";
import TenantCustomizationBindingPage from "./pages/TenantCustomizationBindingPage";
import "./App.css";

const { Header, Sider, Content } = Layout;
const { Title, Text } = Typography;

function App() {
  return (
    <Router>
      <Layout style={{ minHeight: "100vh" }}>
        <Header
          style={{
            display: "flex",
            alignItems: "center",
            padding: "0 32px",
            boxShadow: "0 2px 8px rgba(0, 0, 0, 0.1)",
            zIndex: 1,
            height: "64px",
          }}
        >
          <div
            style={{
              display: "flex",
              alignItems: "center",
              gap: "16px",
              height: "100%",
            }}
          >
            <div style={{ fontSize: "24px", lineHeight: 1 }}>🐀</div>
            <div
              style={{
                display: "flex",
                flexDirection: "column",
                justifyContent: "center",
              }}
            >
              <Title
                level={4}
                style={{
                  color: "white",
                  margin: 0,
                  fontWeight: 600,
                  letterSpacing: "0.5px",
                  lineHeight: 1.2,
                }}
              >
                SanRATS Admin
              </Title>
              <Text
                style={{
                  color: "rgba(255, 255, 255, 0.65)",
                  fontSize: "12px",
                  fontWeight: 400,
                  lineHeight: 1.2,
                }}
              >
                API Gateway Management
              </Text>
            </div>
          </div>
        </Header>
        <Layout>
          <Sider
            width={260}
            style={{
              background: "#fff",
              boxShadow: "2px 0 8px rgba(0, 0, 0, 0.05)",
            }}
          >
            <Menu
              mode="inline"
              defaultSelectedKeys={["dashboard"]}
              style={{
                height: "100%",
                borderRight: 0,
                padding: "16px 8px",
                fontFamily: "'Poppins', sans-serif",
              }}
              items={[
                {
                  key: "dashboard",
                  icon: <DashboardOutlined />,
                  label: "Dashboard",
                  onClick: () => (window.location.href = "/dashboard"),
                },
                {
                  type: "divider",
                },
                {
                  key: "policy-management",
                  icon: <FileTextOutlined />,
                  label: "Policy Management",
                  children: [
                    {
                      key: "generated-policies",
                      icon: <ThunderboltOutlined />,
                      label: "Generated Policies",
                      onClick: () =>
                        (window.location.href = "/policies/generated"),
                    },
                    {
                      key: "policy-approval",
                      icon: <CheckCircleOutlined />,
                      label: "Approval Workflow",
                      onClick: () =>
                        (window.location.href = "/policies/approval"),
                    },
                    {
                      key: "policy-templates",
                      icon: <FileTextOutlined />,
                      label: "Policy Templates",
                      onClick: () =>
                        (window.location.href = "/policy-templates"),
                    },
                    {
                      key: "policy-divergence",
                      icon: <LineChartOutlined />,
                      label: "Shadow Monitoring",
                      onClick: () =>
                        (window.location.href = "/policies/divergence"),
                    },
                  ],
                },
                {
                  type: "divider",
                },
                {
                  key: "tenant-management",
                  icon: <AppstoreOutlined />,
                  label: "Tenant Management",
                  children: [
                    {
                      key: "tenants",
                      icon: <AppstoreOutlined />,
                      label: "Tenants",
                      onClick: () => (window.location.href = "/tenants"),
                    },
                    {
                      key: "customizations",
                      icon: <SettingOutlined />,
                      label: "Customizations",
                      onClick: () => (window.location.href = "/customizations"),
                    },
                    {
                      key: "policy-bindings",
                      icon: <ApiOutlined />,
                      label: "Policy Bindings",
                      onClick: () =>
                        (window.location.href = "/tenant-bindings"),
                    },
                    {
                      key: "customization-bindings",
                      icon: <LinkOutlined />,
                      label: "Customization Bindings",
                      onClick: () =>
                        (window.location.href = "/customization-bindings"),
                    },
                  ],
                },
                {
                  type: "divider",
                },
                {
                  key: "monitoring",
                  icon: <EyeOutlined />,
                  label: "Monitoring",
                  onClick: () =>
                    (window.location.href = "/observability/tenants"),
                },
                {
                  type: "divider",
                },
                {
                  key: "demo",
                  icon: <ExperimentOutlined />,
                  label: "Validation Flow Demo",
                  onClick: () => (window.location.href = "/demo/validation"),
                  style: {
                    background:
                      "linear-gradient(135deg, #667eea 0%, #764ba2 100%)",
                    color: "white",
                    borderRadius: "8px",
                    marginTop: "8px",
                  },
                },
              ]}
            />
          </Sider>
          <Layout style={{ padding: "32px 24px" }}>
            <Content
              style={{
                background: "#fff",
                padding: 32,
                margin: 0,
                minHeight: 280,
                borderRadius: 12,
                boxShadow: "0 2px 8px rgba(0, 0, 0, 0.06)",
              }}
            >
              <Routes>
                <Route
                  path="/"
                  element={<Navigate to="/dashboard" replace />}
                />
                <Route path="/dashboard" element={<TenantDashboard />} />

                {/* Tenant Management */}
                <Route path="/tenants" element={<TenantConfigPage />} />
                <Route
                  path="/tenants/create"
                  element={<TenantConfigCreatePage />}
                />
                <Route
                  path="/tenants/:tenantId/edit"
                  element={<TenantConfigEditPage />}
                />

                {/* Customizations */}
                <Route
                  path="/customizations"
                  element={<CustomizationsPage />}
                />
                <Route
                  path="/customizations/create"
                  element={<CustomizationCreatePage />}
                />
                <Route
                  path="/customizations/:customizationId/edit"
                  element={<CustomizationEditPage />}
                />

                {/* Customization Bindings */}
                <Route
                  path="/customization-bindings"
                  element={<TenantCustomizationBindingPage />}
                />

                {/* Policy Management */}
                <Route
                  path="/policies/generated"
                  element={<GeneratedPoliciesPage />}
                />
                <Route
                  path="/policies/approval"
                  element={<PolicyApprovalPage />}
                />
                <Route
                  path="/policies/divergence"
                  element={<PolicyDivergenceDashboard />}
                />
                <Route
                  path="/policy-templates"
                  element={<PolicyTemplateListPage />}
                />
                <Route
                  path="/policy-templates/create"
                  element={<PolicyTemplateFormPage />}
                />
                <Route
                  path="/policy-templates/:id/edit"
                  element={<PolicyTemplateFormPage />}
                />
                <Route
                  path="/tenant-bindings"
                  element={<TenantPolicyBindingsPage />}
                />

                {/* Observability */}
                <Route
                  path="/observability/tenants"
                  element={<TenantObservabilityPage />}
                />
                <Route
                  path="/observability/tenants/:tenantId"
                  element={<TenantDetailPage />}
                />

                {/* Validation Flow Demo */}
                <Route
                  path="/demo/validation"
                  element={<ValidationFlowDemo />}
                />
              </Routes>
            </Content>
          </Layout>
        </Layout>
      </Layout>
    </Router>
  );
}

export default App;
