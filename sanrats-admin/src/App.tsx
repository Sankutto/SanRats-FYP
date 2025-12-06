import React from "react";
import {
  BrowserRouter as Router,
  Routes,
  Route,
  Navigate,
} from "react-router-dom";
import { Layout, Menu } from "antd";
import {
  FileTextOutlined,
  SettingOutlined,
  DashboardOutlined,
  AppstoreOutlined,
  LinkOutlined,
  BlockOutlined,
} from "@ant-design/icons";
import PolicyListPage from "./pages/PolicyListPage";
import PolicyBuilderPage from "./pages/PolicyBuilderPage";
import TenantConfigPage from "./pages/TenantConfigPage";
import TenantConfigCreatePage from "./pages/TenantConfigCreatePage";
import TenantConfigEditPage from "./pages/TenantConfigEditPage";
import TenantRoutePoliciesPage from "./pages/TenantRoutePoliciesPage";
import TenantDashboard from "./pages/TenantDashboard";
import PolicyTemplateListPage from "./pages/PolicyTemplateListPage";
import PolicyTemplateFormPage from "./pages/PolicyTemplateFormPage";
import TenantPolicyBindingsPage from "./pages/TenantPolicyBindingsPage";
import "./App.css";

const { Header, Sider, Content } = Layout;

function App() {
  return (
    <Router>
      <Layout style={{ minHeight: "100vh" }}>
        <Header
          style={{ display: "flex", alignItems: "center", padding: "0 24px" }}
        >
          <div style={{ color: "white", fontSize: "20px", fontWeight: "bold" }}>
            SanRATS Admin
          </div>
        </Header>
        <Layout>
          <Sider width={250} style={{ background: "#fff" }}>
            <Menu
              mode="inline"
              defaultSelectedKeys={["policies"]}
              style={{ height: "100%", borderRight: 0 }}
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
                      key: "policies",
                      label: "Generated Policies",
                      onClick: () => (window.location.href = "/policies"),
                    },
                    {
                      key: "policy-templates",
                      label: "Policy Templates",
                      onClick: () =>
                        (window.location.href = "/policy-templates"),
                    },
                    {
                      key: "create-template",
                      label: "Create Template",
                      onClick: () =>
                        (window.location.href = "/policy-templates/create"),
                    },
                  ],
                },
                {
                  key: "tenant-management",
                  icon: <AppstoreOutlined />,
                  label: "Tenant Management",
                  children: [
                    {
                      key: "tenants",
                      label: "Tenant Configurations",
                      onClick: () => (window.location.href = "/tenants"),
                    },
                    {
                      key: "tenant-bindings",
                      label: "Policy Bindings",
                      onClick: () =>
                        (window.location.href = "/tenant-bindings"),
                    },
                  ],
                },
              ]}
            />
          </Sider>
          <Layout style={{ padding: "24px" }}>
            <Content
              style={{
                background: "#fff",
                padding: 24,
                margin: 0,
                minHeight: 280,
              }}
            >
              <Routes>
                <Route
                  path="/"
                  element={<Navigate to="/dashboard" replace />}
                />
                <Route path="/dashboard" element={<TenantDashboard />} />

                {/* Policy Management Routes */}
                <Route path="/policies" element={<PolicyListPage />} />
                <Route
                  path="/policies/create"
                  element={<PolicyBuilderPage />}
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

                {/* Tenant Management Routes */}
                <Route path="/tenants" element={<TenantConfigPage />} />
                <Route
                  path="/tenants/create"
                  element={<TenantConfigCreatePage />}
                />
                <Route
                  path="/tenants/:tenantId/edit"
                  element={<TenantConfigEditPage />}
                />
                <Route
                  path="/tenants/:tenantId/routes"
                  element={<TenantRoutePoliciesPage />}
                />
                <Route
                  path="/tenant-bindings"
                  element={<TenantPolicyBindingsPage />}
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
