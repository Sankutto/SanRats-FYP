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
} from "@ant-design/icons";
import PolicyListPage from "./pages/PolicyListPage";
import PolicyBuilderPage from "./pages/PolicyBuilderPage";
import TenantConfigPage from "./pages/TenantConfigPage";
import TenantConfigCreatePage from "./pages/TenantConfigCreatePage";
import TenantConfigEditPage from "./pages/TenantConfigEditPage";
import TenantRoutePoliciesPage from "./pages/TenantRoutePoliciesPage";
import TenantDashboard from "./pages/TenantDashboard";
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
                  key: "policies",
                  icon: <FileTextOutlined />,
                  label: "Policies",
                  onClick: () => (window.location.href = "/policies"),
                },
                {
                  key: "create",
                  icon: <SettingOutlined />,
                  label: "Create Policy",
                  onClick: () => (window.location.href = "/policies/create"),
                },
                {
                  type: "divider",
                },
                {
                  key: "tenants",
                  icon: <SettingOutlined />,
                  label: "Tenant Configurations",
                  onClick: () => (window.location.href = "/tenants"),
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
                <Route path="/policies" element={<PolicyListPage />} />
                <Route
                  path="/policies/create"
                  element={<PolicyBuilderPage />}
                />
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
              </Routes>
            </Content>
          </Layout>
        </Layout>
      </Layout>
    </Router>
  );
}

export default App;
