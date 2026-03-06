import {
  BrowserRouter as Router,
  Routes,
  Route,
  Navigate,
} from "react-router-dom";
import { ThemeProvider, createTheme } from "@mui/material/styles";
import CssBaseline from "@mui/material/CssBaseline";
import { AuthProvider } from "./context/AuthContext";
import { PrivateRoute } from "./components/PrivateRoute";
import Login from "./pages/Login";
import AdminDashboard from "./pages/AdminDashboard";
import TenantAdminDashboard from "./pages/TenantAdminDashboard";
import TenantTaskDashboard from "./pages/TenantTaskDashboard";
import TaskList from "./pages/TaskList";
import UserTaskPage from "./pages/UserTaskPage";
import DeployBPMN from "./pages/DeployBPMN";
import ProcessList from "./pages/ProcessList";
import StartProcess from "./pages/StartProcess";
import ProcessMonitor from "./pages/ProcessMonitor";
import BpmnDesigner from "./pages/BpmnDesigner";
import PolicyManagement from "./pages/PolicyManagement";
import ServiceRegistry from "./pages/ServiceRegistry";
import Unauthorized from "./pages/Unauthorized";

const theme = createTheme({
  palette: {
    primary: {
      main: "#1976d2",
    },
    secondary: {
      main: "#dc004e",
    },
  },
});

function App() {
  return (
    <ThemeProvider theme={theme}>
      <CssBaseline />
      <AuthProvider>
        <Router>
          <Routes>
            <Route path="/login" element={<Login />} />
            <Route path="/unauthorized" element={<Unauthorized />} />

            <Route
              path="/admin"
              element={
                <PrivateRoute requiredRole="SUPER_ADMIN">
                  <AdminDashboard />
                </PrivateRoute>
              }
            />

            <Route
              path="/tenant-admin"
              element={
                <PrivateRoute requiredRole="TENANT_ADMIN">
                  <TenantAdminDashboard />
                </PrivateRoute>
              }
            />

            <Route
              path="/tasks"
              element={
                <PrivateRoute>
                  <TaskList />
                </PrivateRoute>
              }
            />

            <Route
              path="/my-tasks"
              element={
                <PrivateRoute>
                  <TaskList />
                </PrivateRoute>
              }
            />

            <Route
              path="/user-tasks"
              element={
                <PrivateRoute>
                  <UserTaskPage />
                </PrivateRoute>
              }
            />

            <Route
              path="/deploy"
              element={
                <PrivateRoute>
                  <DeployBPMN />
                </PrivateRoute>
              }
            />

            <Route
              path="/design"
              element={
                <PrivateRoute>
                  <BpmnDesigner />
                </PrivateRoute>
              }
            />

            <Route
              path="/processes"
              element={
                <PrivateRoute>
                  <ProcessList />
                </PrivateRoute>
              }
            />

            <Route
              path="/start-process"
              element={
                <PrivateRoute>
                  <StartProcess />
                </PrivateRoute>
              }
            />

            <Route
              path="/monitor"
              element={
                <PrivateRoute>
                  <ProcessMonitor />
                </PrivateRoute>
              }
            />

            <Route
              path="/policies"
              element={
                <PrivateRoute requiredRole="SUPER_ADMIN">
                  <PolicyManagement />
                </PrivateRoute>
              }
            />

            <Route
              path="/services"
              element={
                <PrivateRoute requiredRole="SUPER_ADMIN">
                  <ServiceRegistry />
                </PrivateRoute>
              }
            />

            <Route path="/" element={<Navigate to="/login" replace />} />
          </Routes>
        </Router>
      </AuthProvider>
    </ThemeProvider>
  );
}

export default App;
