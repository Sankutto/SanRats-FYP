import { useState, useEffect } from "react";
import {
  Container,
  Typography,
  Button,
  Box,
  Paper,
  Grid,
  Card,
  CardContent,
  CardActions,
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
  TextField,
  Alert,
  Tabs,
  Tab,
  Chip,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  CircularProgress,
} from "@mui/material";
import AddIcon from "@mui/icons-material/Add";
import PlayArrowIcon from "@mui/icons-material/PlayArrow";
import AssignmentIcon from "@mui/icons-material/Assignment";
import PeopleIcon from "@mui/icons-material/People";
import AssessmentIcon from "@mui/icons-material/Assessment";
import AccessTimeIcon from "@mui/icons-material/AccessTime";
import TrendingUpIcon from "@mui/icons-material/TrendingUp";
import SidebarLayout from "../components/SidebarLayout";
import MetricCard from "../components/MetricCard";
import { workflowService } from "../services/workflowService";
import { policyService } from "../services/policyService";
import { useAuth } from "../context/AuthContext";
import { useNavigate } from "react-router-dom";

export default function TenantAdminDashboard() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [activeTab, setActiveTab] = useState(0);
  const [processes, setProcesses] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [openDeployDialog, setOpenDeployDialog] = useState(false);
  const [openStartDialog, setOpenStartDialog] = useState(false);
  const [selectedProcess, setSelectedProcess] = useState(null);
  const [deploymentData, setDeploymentData] = useState({
    processName: "",
    category: "workflow",
    bpmnXml: "",
  });
  const [startData, setStartData] = useState({
    processDefinitionKey: "",
    businessKey: "",
    variables: "",
  });
  const [auditLogs, setAuditLogs] = useState([]);
  const [auditLoading, setAuditLoading] = useState(false);
  const [auditFilters, setAuditFilters] = useState({
    tenantId: user?.tenantId || "",
    policyId: "",
    from: "",
    to: "",
  });

  useEffect(() => {
    loadProcesses();
  }, []);

  useEffect(() => {
    if (activeTab === 2) {
      loadAuditLogs();
    }
  }, [activeTab]);

  const loadProcesses = async () => {
    setLoading(true);
    try {
      const data = await workflowService.listProcesses(user.tenantId);
      setProcesses(data);
      setError("");
    } catch (err) {
      setError("Failed to load processes");
    } finally {
      setLoading(false);
    }
  };

  const handleDeployProcess = async () => {
    try {
      await workflowService.deployProcess(user.tenantId, deploymentData);
      setOpenDeployDialog(false);
      setDeploymentData({ processName: "", category: "workflow", bpmnXml: "" });
      loadProcesses();
    } catch (err) {
      setError(err.response?.data?.message || "Failed to deploy process");
    }
  };

  const handleStartProcess = async () => {
    try {
      // Parse variables if it's a string
      let parsedVariables = {};
      if (startData.variables && startData.variables.trim() !== "") {
        try {
          parsedVariables = JSON.parse(startData.variables);
        } catch (err) {
          setError("Invalid JSON in variables field");
          return;
        }
      }

      const dataToSend = {
        ...startData,
        variables: parsedVariables,
      };

      await workflowService.startProcess(user.tenantId, dataToSend);
      setOpenStartDialog(false);
      setStartData({
        processDefinitionKey: "",
        businessKey: "",
        variables: "",
      });
      setError("");
      alert("Process instance started successfully!");
    } catch (err) {
      setError(err.response?.data?.message || "Failed to start process");
    }
  };

  const openStartProcessDialog = (process) => {
    setSelectedProcess(process);
    setStartData({
      processDefinitionKey: process.processDefinitionKey,
      businessKey: "",
      variables: "",
    });
    setOpenStartDialog(true);
  };

  const toIsoInstant = (value) => {
    if (!value) return undefined;
    const parsed = new Date(value);
    if (Number.isNaN(parsed.getTime())) return undefined;
    return parsed.toISOString();
  };

  const loadAuditLogs = async () => {
    setAuditLoading(true);
    try {
      const query = {
        tenantId:
          user?.role === "SUPER_ADMIN"
            ? auditFilters.tenantId || undefined
            : user?.tenantId,
        policyId: auditFilters.policyId || undefined,
        from: toIsoInstant(auditFilters.from),
        to: toIsoInstant(auditFilters.to),
      };
      const data = await policyService.getPolicyAuditLogs(query);
      setAuditLogs(data);
      setError("");
    } catch (err) {
      setError(err.response?.data?.message || "Failed to load policy audit logs");
    } finally {
      setAuditLoading(false);
    }
  };

  return (
    <SidebarLayout>
      <Box sx={{ p: 4 }}>
        {/* Header */}
        <Box sx={{ mb: 4 }}>
          <Typography
            variant="h4"
            sx={{ fontWeight: 700, color: "#1e293b", mb: 1 }}
          >
            Dashboard
          </Typography>
          <Typography variant="body2" sx={{ color: "#64748b" }}>
            Welcome to {user?.tenantId || "Workflow Platform"}
          </Typography>
        </Box>

        {error && (
          <Alert severity="error" sx={{ mb: 3 }} onClose={() => setError("")}>
            {error}
          </Alert>
        )}

        {/* Metrics Cards */}
        <Grid container spacing={3} sx={{ mb: 4 }}>
          <Grid item xs={12} sm={6} md={3}>
            <MetricCard
              title="Total Processes"
              value={processes.length}
              icon={<AssessmentIcon />}
              color="#3b82f6"
              loading={loading}
            />
          </Grid>
          <Grid item xs={12} sm={6} md={3}>
            <MetricCard
              title="Active Instances"
              value="0"
              icon={<TrendingUpIcon />}
              color="#f59e0b"
              loading={loading}
            />
          </Grid>
          <Grid item xs={12} sm={6} md={3}>
            <MetricCard
              title="Pending Tasks"
              value="0"
              icon={<AccessTimeIcon />}
              color="#10b981"
              loading={loading}
            />
          </Grid>
          <Grid item xs={12} sm={6} md={3}>
            <MetricCard
              title="Completed Today"
              value="0"
              icon={<AssignmentIcon />}
              color="#8b5cf6"
              loading={loading}
            />
          </Grid>
        </Grid>

        {/* Tenant-Specific Features */}
        <Card sx={{ mb: 4 }}>
          <CardContent>
            <Typography variant="h6" sx={{ fontWeight: 600, mb: 2 }}>
              Tenant-Specific Features
            </Typography>
            <Box sx={{ mb: 1 }}>
              <Typography variant="body2" color="text.secondary">
                <strong>Active Tenant:</strong> {user?.tenantId || "N/A"}
              </Typography>
            </Box>
            <Box sx={{ mb: 1 }}>
              <Typography variant="body2" color="text.secondary">
                <strong>User Role:</strong> {user?.role || "N/A"}
              </Typography>
            </Box>
            <Box sx={{ mt: 2 }}>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
                <strong>Enabled Features:</strong>
              </Typography>
              <Box sx={{ display: "flex", gap: 1, flexWrap: "wrap" }}>
                <Chip label="policy-injection" size="small" color="primary" />
                <Chip label="event-driven" size="small" color="primary" />
                <Chip label="multi-tenant" size="small" color="primary" />
              </Box>
            </Box>
          </CardContent>
        </Card>

        {/* Action Buttons */}
        <Box sx={{ display: "flex", gap: 2, mb: 3 }}>
          <Button
            variant="outlined"
            startIcon={<AssignmentIcon />}
            onClick={() => navigate("/my-tasks")}
          >
            My Tasks
          </Button>
          <Button
            variant="contained"
            startIcon={<AddIcon />}
            onClick={() => setOpenDeployDialog(true)}
          >
            Deploy Workflow
          </Button>
        </Box>

        <Paper sx={{ mb: 3 }}>
          <Tabs value={activeTab} onChange={(e, v) => setActiveTab(v)}>
            <Tab label="Deployed Processes" />
            <Tab label="Process Instances" />
            <Tab label="Policy Audit Logs" />
          </Tabs>
        </Paper>

        {activeTab === 0 && (
          <Grid container spacing={3}>
            {processes.map((process) => (
              <Grid item xs={12} md={6} key={process.processDefinitionId}>
                <Card>
                  <CardContent>
                    <Typography variant="h6" gutterBottom>
                      {process.processName || process.processDefinitionKey}
                    </Typography>
                    <Typography variant="body2" color="textSecondary">
                      Key: {process.processDefinitionKey}
                    </Typography>
                    <Typography variant="body2" color="textSecondary">
                      Version: {process.version}
                    </Typography>
                    <Box sx={{ mt: 1 }}>
                      <Chip
                        label={`Tenant: ${process.tenantId}`}
                        size="small"
                      />
                    </Box>
                  </CardContent>
                  <CardActions>
                    <Button
                      size="small"
                      startIcon={<PlayArrowIcon />}
                      onClick={() => openStartProcessDialog(process)}
                    >
                      Start Instance
                    </Button>
                  </CardActions>
                </Card>
              </Grid>
            ))}
            {processes.length === 0 && !loading && (
              <Grid item xs={12}>
                <Paper sx={{ p: 3, textAlign: "center" }}>
                  <Typography color="textSecondary">
                    No processes deployed. Deploy a BPMN workflow to get
                    started.
                  </Typography>
                </Paper>
              </Grid>
            )}
          </Grid>
        )}

        {activeTab === 1 && (
          <Paper sx={{ p: 3, textAlign: "center" }}>
            <Typography color="textSecondary">
              Process instances will be displayed here.
            </Typography>
          </Paper>
        )}

        {activeTab === 2 && (
          <Paper sx={{ p: 3 }}>
            <Typography variant="h6" sx={{ mb: 2, fontWeight: 600 }}>
              Policy Audit Logs
            </Typography>

            <Box sx={{ display: "flex", gap: 2, flexWrap: "wrap", mb: 2 }}>
              {user?.role === "SUPER_ADMIN" && (
                <TextField
                  label="Tenant ID"
                  size="small"
                  value={auditFilters.tenantId}
                  onChange={(e) =>
                    setAuditFilters((prev) => ({
                      ...prev,
                      tenantId: e.target.value,
                    }))
                  }
                />
              )}
              <TextField
                label="Policy ID"
                size="small"
                value={auditFilters.policyId}
                onChange={(e) =>
                  setAuditFilters((prev) => ({
                    ...prev,
                    policyId: e.target.value,
                  }))
                }
              />
              <TextField
                label="From"
                type="datetime-local"
                size="small"
                InputLabelProps={{ shrink: true }}
                value={auditFilters.from}
                onChange={(e) =>
                  setAuditFilters((prev) => ({
                    ...prev,
                    from: e.target.value,
                  }))
                }
              />
              <TextField
                label="To"
                type="datetime-local"
                size="small"
                InputLabelProps={{ shrink: true }}
                value={auditFilters.to}
                onChange={(e) =>
                  setAuditFilters((prev) => ({
                    ...prev,
                    to: e.target.value,
                  }))
                }
              />
              <Button variant="contained" onClick={loadAuditLogs}>
                Refresh
              </Button>
            </Box>

            {auditLoading ? (
              <Box sx={{ display: "flex", justifyContent: "center", py: 4 }}>
                <CircularProgress size={28} />
              </Box>
            ) : (
              <TableContainer component={Paper} variant="outlined">
                <Table size="small">
                  <TableHead>
                    <TableRow>
                      <TableCell>Time</TableCell>
                      <TableCell>Action</TableCell>
                      <TableCell>Tenant</TableCell>
                      <TableCell>Policy ID</TableCell>
                      <TableCell>Actor</TableCell>
                      <TableCell>Role</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {auditLogs.map((log) => (
                      <TableRow key={log.id}>
                        <TableCell>
                          {log.occurredAt
                            ? new Date(log.occurredAt).toLocaleString()
                            : "-"}
                        </TableCell>
                        <TableCell>{log.action || "-"}</TableCell>
                        <TableCell>{log.tenantId || "-"}</TableCell>
                        <TableCell>{log.policyId || "-"}</TableCell>
                        <TableCell>{log.actor || "-"}</TableCell>
                        <TableCell>{log.actorRole || "-"}</TableCell>
                      </TableRow>
                    ))}
                    {auditLogs.length === 0 && (
                      <TableRow>
                        <TableCell colSpan={6} align="center">
                          No audit logs found for selected filters.
                        </TableCell>
                      </TableRow>
                    )}
                  </TableBody>
                </Table>
              </TableContainer>
            )}
          </Paper>
        )}

        {/* Deploy Process Dialog */}
        <Dialog
          open={openDeployDialog}
          onClose={() => setOpenDeployDialog(false)}
          maxWidth="md"
          fullWidth
        >
          <DialogTitle>Deploy BPMN Workflow</DialogTitle>
          <DialogContent>
            <TextField
              autoFocus
              margin="dense"
              label="Process Name"
              fullWidth
              required
              value={deploymentData.processName}
              onChange={(e) =>
                setDeploymentData({
                  ...deploymentData,
                  processName: e.target.value,
                })
              }
            />
            <TextField
              margin="dense"
              label="Category"
              fullWidth
              value={deploymentData.category}
              onChange={(e) =>
                setDeploymentData({
                  ...deploymentData,
                  category: e.target.value,
                })
              }
            />
            <TextField
              margin="dense"
              label="BPMN XML"
              fullWidth
              required
              multiline
              rows={10}
              value={deploymentData.bpmnXml}
              onChange={(e) =>
                setDeploymentData({
                  ...deploymentData,
                  bpmnXml: e.target.value,
                })
              }
              helperText="Paste your BPMN 2.0 XML content here or design it in Flowable Modeler"
            />
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setOpenDeployDialog(false)}>Cancel</Button>
            <Button onClick={handleDeployProcess} variant="contained">
              Deploy
            </Button>
          </DialogActions>
        </Dialog>

        {/* Start Process Dialog */}
        <Dialog
          open={openStartDialog}
          onClose={() => setOpenStartDialog(false)}
          maxWidth="sm"
          fullWidth
        >
          <DialogTitle>Start Process Instance</DialogTitle>
          <DialogContent>
            <Typography variant="body2" color="textSecondary" sx={{ mb: 2 }}>
              Process: {selectedProcess?.processName}
            </Typography>
            <TextField
              margin="dense"
              label="Business Key (Optional)"
              fullWidth
              value={startData.businessKey}
              onChange={(e) =>
                setStartData({ ...startData, businessKey: e.target.value })
              }
              helperText="Unique identifier for this process instance"
            />
            <TextField
              margin="dense"
              label="Variables (JSON)"
              fullWidth
              multiline
              rows={4}
              value={startData.variables}
              onChange={(e) => {
                setStartData({ ...startData, variables: e.target.value });
              }}
              helperText='Example: {"requestedBy": "user1", "amount": 1000}'
            />
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setOpenStartDialog(false)}>Cancel</Button>
            <Button onClick={handleStartProcess} variant="contained">
              Start Process
            </Button>
          </DialogActions>
        </Dialog>
      </Box>
    </SidebarLayout>
  );
}
