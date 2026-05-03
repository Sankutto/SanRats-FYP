import { useState, useEffect } from "react";
import {
  Box,
  Typography,
  Button,
  Paper,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
  TextField,
  Alert,
  Chip,
  IconButton,
  MenuItem,
  FormControlLabel,
  Switch,
  Grid,
  Select,
  InputLabel,
  FormControl,
  CircularProgress,
  Tooltip,
} from "@mui/material";
import AddIcon from "@mui/icons-material/Add";
import EditIcon from "@mui/icons-material/Edit";
import DeleteIcon from "@mui/icons-material/Delete";
import RefreshIcon from "@mui/icons-material/Refresh";
import PowerSettingsNewIcon from "@mui/icons-material/PowerSettingsNew";
import HistoryIcon from "@mui/icons-material/History";
import RestoreIcon from "@mui/icons-material/Restore";
import VerifiedIcon from "@mui/icons-material/Verified";
import WarningAmberIcon from "@mui/icons-material/WarningAmber";
import SidebarLayout from "../components/SidebarLayout";
import { policyService } from "../services/policyService";

export default function PolicyManagement() {
  const [policies, setPolicies] = useState([]);
  const [services, setServices] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [openDialog, setOpenDialog] = useState(false);
  const [openVersionsDialog, setOpenVersionsDialog] = useState(false);
  const [editingPolicy, setEditingPolicy] = useState(null);
  const [selectedPolicy, setSelectedPolicy] = useState(null);
  const [versions, setVersions] = useState([]);
  const [loadingVersions, setLoadingVersions] = useState(false);
  const [filterTenant, setFilterTenant] = useState("");
  // Tenant / process / activity lists for dropdowns
  const [tenants, setTenants] = useState([]);
  const [allProcesses, setAllProcesses] = useState([]);
  const [formActivities, setFormActivities] = useState([]);
  const [loadingActivities, setLoadingActivities] = useState(false);
  // Validation
  const [validationResult, setValidationResult] = useState(null);
  const [validating, setValidating] = useState(false);
  const [validateTenant, setValidateTenant] = useState("");
  const [validateProcess, setValidateProcess] = useState("");
  const [formData, setFormData] = useState({
    tenantId: "",
    processKey: "",
    activityId: "",
    injectionPoint: "BEFORE",
    serviceKey: "",
    serviceName: "",
    priority: 1,
    async: false,
    active: true,
    lifecycleStatus: "DRAFT",
    condition: "",
    timeoutMs: 5000,
    maxRetries: 3,
    failureMode: "CONTINUE",
  });

  useEffect(() => {
    loadPolicies();
    loadServices();
    loadTenants();
    loadAllProcesses();
  }, []);

  useEffect(() => {
    if (filterTenant) {
      loadPolicies(filterTenant);
    } else {
      loadPolicies();
    }
  }, [filterTenant]);

  const loadPolicies = async (tenantId = "") => {
    setLoading(true);
    try {
      const data = await policyService.getPolicies(tenantId);
      setPolicies(data);
      setError("");
    } catch (err) {
      setError("Failed to load policies");
    } finally {
      setLoading(false);
    }
  };

  const loadServices = async () => {
    try {
      const data = await policyService.getServices(true);
      setServices(data);
    } catch (err) {
      console.error("Failed to load services", err);
    }
  };

  const loadTenants = async () => {
    try {
      const data = await policyService.getTenants();
      setTenants(Array.isArray(data) ? data : []);
    } catch (err) {
      console.error("Failed to load tenants", err);
    }
  };

  const loadAllProcesses = async () => {
    try {
      const data = await policyService.getAllProcesses();
      setAllProcesses(Array.isArray(data) ? data : []);
    } catch (err) {
      console.error("Failed to load processes", err);
    }
  };

  const loadActivitiesForProcess = async (processKey) => {
    if (!processKey) {
      setFormActivities([]);
      return;
    }
    setLoadingActivities(true);
    try {
      const data = await policyService.getProcessActivities(processKey);
      setFormActivities(Array.isArray(data) ? data : []);
    } catch (err) {
      console.error("Failed to load activities", err);
      setFormActivities([]);
    } finally {
      setLoadingActivities(false);
    }
  };

  const handleValidate = async () => {
    if (!validateTenant || !validateProcess) return;
    setValidating(true);
    setValidationResult(null);
    try {
      const result = await policyService.validatePolicies(validateTenant, validateProcess);
      setValidationResult(result);
    } catch (err) {
      setError(err.response?.data?.message || "Validation failed");
    } finally {
      setValidating(false);
    }
  };

  const handleOpenDialog = (policy = null) => {
    if (policy) {
      setEditingPolicy(policy);
      // Pre-load activities for this process key
      loadActivitiesForProcess(policy.processKey);
      setFormData({
        tenantId: policy.tenantId,
        processKey: policy.processKey,
        activityId: policy.activityId,
        injectionPoint: policy.injectionPoint,
        serviceKey: policy.serviceKey,
        serviceName: policy.serviceName,
        priority: policy.priority || 1,
        async: policy.async || false,
        active: policy.active !== false,
        lifecycleStatus: policy.lifecycleStatus || "DRAFT",
        condition: policy.condition || "",
        timeoutMs: policy.timeoutMs || 5000,
        maxRetries: policy.maxRetries || 3,
        failureMode: policy.failureMode || "CONTINUE",
      });
    } else {
      setEditingPolicy(null);
      setFormActivities([]);
      setFormData({
        tenantId: filterTenant || "",
        processKey: "",
        activityId: "",
        injectionPoint: "BEFORE",
        serviceKey: "",
        serviceName: "",
        priority: 1,
        async: false,
        active: false,
        lifecycleStatus: "DRAFT",
        condition: "",
        timeoutMs: 5000,
        maxRetries: 3,
        failureMode: "CONTINUE",
      });
    }
    setOpenDialog(true);
  };

  const handleCloseDialog = () => {
    setOpenDialog(false);
    setEditingPolicy(null);
    setError("");
  };

  const handleOpenVersionsDialog = async (policy) => {
    setSelectedPolicy(policy);
    setOpenVersionsDialog(true);
    setLoadingVersions(true);
    try {
      const data = await policyService.getPolicyVersions(policy.id);
      setVersions(data);
      setError("");
    } catch (err) {
      setError(err.response?.data?.message || "Failed to load policy versions");
      setVersions([]);
    } finally {
      setLoadingVersions(false);
    }
  };

  const handleRollback = async (version) => {
    if (!selectedPolicy) return;
    if (!window.confirm(`Rollback policy to version ${version}?`)) return;

    try {
      await policyService.rollbackPolicy(selectedPolicy.id, version);
      setSuccess(`Rolled back to version ${version}`);
      loadPolicies(filterTenant);
      const data = await policyService.getPolicyVersions(selectedPolicy.id);
      setVersions(data);
      setTimeout(() => setSuccess(""), 3000);
    } catch (err) {
      setError(err.response?.data?.message || "Failed to rollback policy");
    }
  };

  const handleServiceChange = (serviceKey) => {
    const service = services.find((s) => s.serviceKey === serviceKey);
    setFormData({
      ...formData,
      serviceKey,
      serviceName: service?.serviceName || "",
    });
  };

  const handleSubmit = async () => {
    try {
      const payload = {
        ...formData,
        active: formData.lifecycleStatus === "ACTIVE" ? true : formData.active,
      };
      if (editingPolicy) {
        await policyService.updatePolicy(editingPolicy.id, payload);
        setSuccess("Policy updated successfully");
      } else {
        await policyService.createPolicy(payload);
        setSuccess("Policy created successfully");
      }
      handleCloseDialog();
      loadPolicies(filterTenant);
      setTimeout(() => setSuccess(""), 3000);
    } catch (err) {
      setError(err.response?.data?.message || "Failed to save policy");
    }
  };

  const handleDelete = async (id) => {
    if (!window.confirm("Are you sure you want to delete this policy?")) {
      return;
    }
    try {
      await policyService.deletePolicy(id);
      setSuccess("Policy deleted successfully");
      loadPolicies(filterTenant);
      setTimeout(() => setSuccess(""), 3000);
    } catch (err) {
      setError("Failed to delete policy");
    }
  };

  const handleToggleActive = async (policy) => {
    try {
      if (policy.active) {
        await policyService.deactivatePolicy(policy.id);
        setSuccess("Policy deactivated");
      } else {
        await policyService.activatePolicy(policy.id);
        setSuccess("Policy activated");
      }
      loadPolicies(filterTenant);
      setTimeout(() => setSuccess(""), 3000);
    } catch (err) {
      setError("Failed to toggle policy status");
    }
  };

  const getInjectionPointColor = (point) => {
    switch (point) {
      case "BEFORE":
        return "primary";
      case "AFTER":
        return "success";
      case "ON_ERROR":
        return "error";
      default:
        return "default";
    }
  };

  return (
    <SidebarLayout>
      <Box sx={{ p: 4 }}>
        <Box sx={{ display: "flex", justifyContent: "space-between", mb: 3 }}>
          <Typography variant="h4" component="h1">
            Policy Management
          </Typography>
          <Box sx={{ display: "flex", gap: 1, alignItems: "center" }}>
            <FormControl size="small" sx={{ minWidth: 200 }}>
              <InputLabel>Filter by Tenant</InputLabel>
              <Select
                value={filterTenant}
                label="Filter by Tenant"
                onChange={(e) => setFilterTenant(e.target.value)}
                displayEmpty
              >
                <MenuItem value="">All Tenants</MenuItem>
                {tenants.map((t) => (
                  <MenuItem key={t.tenantId} value={t.tenantId}>
                    {t.tenantId}{t.name ? ` — ${t.name}` : ""}
                  </MenuItem>
                ))}
              </Select>
            </FormControl>
            <IconButton
              onClick={() => loadPolicies(filterTenant)}
              disabled={loading}
            >
              <RefreshIcon />
            </IconButton>
            <Button
              variant="contained"
              startIcon={<AddIcon />}
              onClick={() => handleOpenDialog()}
            >
              Add Policy
            </Button>
          </Box>
        </Box>

        {/* ── Validation Panel ── */}
        <Paper variant="outlined" sx={{ p: 2, mb: 3 }}>
          <Typography variant="subtitle1" sx={{ fontWeight: 600, mb: 1.5 }}>
            Validate Injection Flow
          </Typography>
          <Box sx={{ display: "flex", gap: 1.5, flexWrap: "wrap", alignItems: "center", mb: 2 }}>
            <FormControl size="small" sx={{ minWidth: 200 }}>
              <InputLabel>Tenant</InputLabel>
              <Select
                value={validateTenant}
                label="Tenant"
                onChange={(e) => { setValidateTenant(e.target.value); setValidationResult(null); }}
              >
                {tenants.map((t) => (
                  <MenuItem key={t.tenantId} value={t.tenantId}>
                    {t.tenantId}
                  </MenuItem>
                ))}
              </Select>
            </FormControl>
            <FormControl size="small" sx={{ minWidth: 220 }}>
              <InputLabel>Process</InputLabel>
              <Select
                value={validateProcess}
                label="Process"
                onChange={(e) => { setValidateProcess(e.target.value); setValidationResult(null); }}
              >
                {allProcesses.map((p) => (
                  <MenuItem key={p.processKey} value={p.processKey}>
                    {p.processName || p.processKey}
                  </MenuItem>
                ))}
              </Select>
            </FormControl>
            <Button
              variant="outlined"
              startIcon={validating ? <CircularProgress size={16} /> : <VerifiedIcon />}
              onClick={handleValidate}
              disabled={!validateTenant || !validateProcess || validating}
            >
              Validate
            </Button>
          </Box>

          {validationResult && (
            <Box>
              <Alert
                severity={validationResult.valid ? "success" : "error"}
                sx={{ mb: 1.5 }}
              >
                {validationResult.valid
                  ? `Flow is valid — ${validationResult.policies?.length ?? 0} active policies for ${validationResult.processKey}`
                  : `${validationResult.errors?.length} error(s) found — fix before running workflows`}
              </Alert>

              {validationResult.errors?.length > 0 && (
                <Alert severity="error" sx={{ mb: 1 }}>
                  {validationResult.errors.map((e, i) => (
                    <div key={i}>• {e}</div>
                  ))}
                </Alert>
              )}
              {validationResult.warnings?.length > 0 && (
                <Alert severity="warning" sx={{ mb: 1 }}>
                  {validationResult.warnings.map((w, i) => (
                    <div key={i}>• {w}</div>
                  ))}
                </Alert>
              )}

              {validationResult.activities?.length > 0 && (
                <TableContainer component={Paper} variant="outlined">
                  <Table size="small">
                    <TableHead>
                      <TableRow sx={{ backgroundColor: "#f5f5f5" }}>
                        <TableCell>Activity</TableCell>
                        <TableCell>Type</TableCell>
                        <TableCell align="center">BEFORE</TableCell>
                        <TableCell align="center">AFTER</TableCell>
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {validationResult.activities.map((a) => (
                        <TableRow key={a.activityId}>
                          <TableCell>
                            <Typography variant="body2" fontWeight={600}>{a.activityName}</Typography>
                            <Typography variant="caption" color="text.secondary">{a.activityId}</Typography>
                          </TableCell>
                          <TableCell>
                            <Chip label={a.activityType} size="small" variant="outlined" />
                          </TableCell>
                          <TableCell align="center">
                            {a.hasBefore
                              ? <Chip label="✓" size="small" color="success" />
                              : <Chip label="—" size="small" variant="outlined" />}
                          </TableCell>
                          <TableCell align="center">
                            {a.hasAfter
                              ? <Chip label="✓" size="small" color="success" />
                              : <Chip label="—" size="small" variant="outlined" />}
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </TableContainer>
              )}
            </Box>
          )}
        </Paper>

        {error && (
          <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError("")}>
            {error}
          </Alert>
        )}

        {success && (
          <Alert
            severity="success"
            sx={{ mb: 2 }}
            onClose={() => setSuccess("")}
          >
            {success}
          </Alert>
        )}

        <TableContainer component={Paper}>
          <Table>
            <TableHead>
              <TableRow>
                <TableCell>Tenant</TableCell>
                <TableCell>Process Key</TableCell>
                <TableCell>Activity ID</TableCell>
                <TableCell>Injection Point</TableCell>
                <TableCell>Service</TableCell>
                <TableCell>Priority</TableCell>
                <TableCell>Lifecycle</TableCell>
                <TableCell>Failure Mode</TableCell>
                <TableCell>Version</TableCell>
                <TableCell>Status</TableCell>
                <TableCell>Actions</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {policies.map((policy) => (
                <TableRow key={policy.id}>
                  <TableCell>
                    <Chip
                      label={policy.tenantId}
                      size="small"
                      variant="outlined"
                    />
                  </TableCell>
                  <TableCell>
                    <Typography variant="body2" fontWeight="bold">
                      {policy.processKey}
                    </Typography>
                  </TableCell>
                  <TableCell>{policy.activityId}</TableCell>
                  <TableCell>
                    <Chip
                      label={policy.injectionPoint}
                      size="small"
                      color={getInjectionPointColor(policy.injectionPoint)}
                    />
                  </TableCell>
                  <TableCell>
                    <Typography variant="body2">
                      {policy.serviceName}
                    </Typography>
                    <Typography variant="caption" color="textSecondary">
                      {policy.serviceKey}
                    </Typography>
                  </TableCell>
                  <TableCell>
                    <Chip label={policy.priority} size="small" />
                  </TableCell>
                  <TableCell>
                    <Chip
                      label={policy.lifecycleStatus || "ACTIVE"}
                      size="small"
                      color={(policy.lifecycleStatus || "ACTIVE") === "ACTIVE" ? "success" : "warning"}
                    />
                  </TableCell>
                  <TableCell>
                    <Chip
                      label={policy.failureMode || "CONTINUE"}
                      size="small"
                      color={(policy.failureMode || "CONTINUE") === "FAIL_ACTIVITY" ? "error" : "default"}
                    />
                  </TableCell>
                  <TableCell>
                    <Chip
                      label={policy.version ? `v${policy.version}` : "v1"}
                      size="small"
                      color="info"
                      variant="outlined"
                    />
                  </TableCell>
                  <TableCell>
                    <Chip
                      label={policy.active ? "Active" : "Inactive"}
                      size="small"
                      color={policy.active ? "success" : "default"}
                    />
                  </TableCell>
                  <TableCell>
                    <IconButton
                      size="small"
                      onClick={() => handleToggleActive(policy)}
                      color={policy.active ? "default" : "primary"}
                    >
                      <PowerSettingsNewIcon />
                    </IconButton>
                    <Button size="small" onClick={async () => { await policyService.submitPolicy(policy.id); loadPolicies(filterTenant); }}>
                      Submit
                    </Button>
                    <Button size="small" onClick={async () => { await policyService.approvePolicy(policy.id); loadPolicies(filterTenant); }}>
                      Approve
                    </Button>
                    <Button size="small" onClick={async () => { await policyService.activatePolicy(policy.id); loadPolicies(filterTenant); }}>
                      Activate
                    </Button>
                    <Button size="small" color="warning" onClick={async () => { await policyService.retirePolicy(policy.id); loadPolicies(filterTenant); }}>
                      Retire
                    </Button>
                    <IconButton
                      size="small"
                      onClick={() => handleOpenDialog(policy)}
                    >
                      <EditIcon />
                    </IconButton>
                    <IconButton
                      size="small"
                      onClick={() => handleOpenVersionsDialog(policy)}
                    >
                      <HistoryIcon />
                    </IconButton>
                    <IconButton
                      size="small"
                      onClick={() => handleDelete(policy.id)}
                      color="error"
                    >
                      <DeleteIcon />
                    </IconButton>
                  </TableCell>
                </TableRow>
              ))}
              {policies.length === 0 && !loading && (
                <TableRow>
                  <TableCell colSpan={11} align="center">
                    <Typography color="textSecondary">
                      No policies found. Create your first injection policy!
                    </Typography>
                  </TableCell>
                </TableRow>
              )}
            </TableBody>
          </Table>
        </TableContainer>

        {/* Add/Edit Dialog */}
        <Dialog
          open={openDialog}
          onClose={handleCloseDialog}
          maxWidth="md"
          fullWidth
        >
          <DialogTitle>
            {editingPolicy ? "Edit Policy" : "Create New Policy"}
          </DialogTitle>
          <DialogContent>
            <Box sx={{ mt: 2 }}>
              <Grid container spacing={2}>
                <Grid item xs={12} md={6}>
                  <FormControl fullWidth required>
                    <InputLabel>Tenant</InputLabel>
                    <Select
                      value={formData.tenantId}
                      label="Tenant"
                      onChange={(e) =>
                        setFormData({ ...formData, tenantId: e.target.value })
                      }
                    >
                      {tenants.map((t) => (
                        <MenuItem key={t.tenantId} value={t.tenantId}>
                          {t.tenantId}{t.name ? ` — ${t.name}` : ""}
                        </MenuItem>
                      ))}
                    </Select>
                  </FormControl>
                </Grid>
                <Grid item xs={12} md={6}>
                  <FormControl fullWidth required>
                    <InputLabel>Process Key</InputLabel>
                    <Select
                      value={formData.processKey}
                      label="Process Key"
                      onChange={(e) => {
                        const key = e.target.value;
                        setFormData({ ...formData, processKey: key, activityId: "" });
                        loadActivitiesForProcess(key);
                      }}
                    >
                      {allProcesses.map((p) => (
                        <MenuItem key={p.processKey} value={p.processKey}>
                          {p.processName || p.processKey}
                        </MenuItem>
                      ))}
                    </Select>
                  </FormControl>
                </Grid>
                <Grid item xs={12} md={6}>
                  <FormControl fullWidth required>
                    <InputLabel>Activity ID{loadingActivities ? " (loading…)" : ""}</InputLabel>
                    <Select
                      value={formData.activityId}
                      label={`Activity ID${loadingActivities ? " (loading…)" : ""}`}
                      onChange={(e) =>
                        setFormData({ ...formData, activityId: e.target.value })
                      }
                      disabled={loadingActivities || formActivities.length === 0}
                    >
                      {formActivities.map((a) => (
                        <MenuItem key={a.activityId} value={a.activityId}>
                          {a.activityName} ({a.activityId}) — {a.activityType}
                        </MenuItem>
                      ))}
                    </Select>
                  </FormControl>
                </Grid>
                <Grid item xs={12} md={6}>
                  <TextField
                    label="Injection Point"
                    select
                    fullWidth
                    required
                    value={formData.injectionPoint}
                    onChange={(e) =>
                      setFormData({
                        ...formData,
                        injectionPoint: e.target.value,
                      })
                    }
                  >
                    <MenuItem value="BEFORE">
                      BEFORE - Execute before activity
                    </MenuItem>
                    <MenuItem value="AFTER">
                      AFTER - Execute after activity
                    </MenuItem>
                    <MenuItem value="ON_ERROR">
                      ON_ERROR - Execute on error
                    </MenuItem>
                  </TextField>
                </Grid>
                <Grid item xs={12}>
                  <TextField
                    label="Service"
                    select
                    fullWidth
                    required
                    value={formData.serviceKey}
                    onChange={(e) => handleServiceChange(e.target.value)}
                  >
                    {services.map((service) => (
                      <MenuItem
                        key={service.serviceKey}
                        value={service.serviceKey}
                      >
                        {service.serviceName} ({service.serviceKey})
                      </MenuItem>
                    ))}
                  </TextField>
                </Grid>
                <Grid item xs={12} md={4}>
                  <TextField
                    label="Priority"
                    type="number"
                    fullWidth
                    value={formData.priority}
                    onChange={(e) =>
                      setFormData({
                        ...formData,
                        priority: parseInt(e.target.value),
                      })
                    }
                    helperText="Execution order (1 = first)"
                  />
                </Grid>
                <Grid item xs={12} md={4}>
                  <TextField
                    label="Timeout (ms)"
                    type="number"
                    fullWidth
                    value={formData.timeoutMs}
                    onChange={(e) =>
                      setFormData({
                        ...formData,
                        timeoutMs: parseInt(e.target.value),
                      })
                    }
                  />
                </Grid>
                <Grid item xs={12} md={4}>
                  <TextField
                    label="Max Retries"
                    type="number"
                    fullWidth
                    value={formData.maxRetries}
                    onChange={(e) =>
                      setFormData({
                        ...formData,
                        maxRetries: parseInt(e.target.value),
                      })
                    }
                  />
                </Grid>
                <Grid item xs={12} md={6}>
                  <TextField
                    label="Lifecycle Status"
                    select
                    fullWidth
                    value={formData.lifecycleStatus}
                    onChange={(e) =>
                      setFormData({
                        ...formData,
                        lifecycleStatus: e.target.value,
                      })
                    }
                  >
                    <MenuItem value="DRAFT">DRAFT</MenuItem>
                    <MenuItem value="PENDING_APPROVAL">PENDING_APPROVAL</MenuItem>
                    <MenuItem value="APPROVED">APPROVED</MenuItem>
                    <MenuItem value="ACTIVE">ACTIVE</MenuItem>
                    <MenuItem value="RETIRED">RETIRED</MenuItem>
                  </TextField>
                </Grid>
                <Grid item xs={12} md={4}>
                  <TextField
                    label="On Injection Failure"
                    select
                    fullWidth
                    value={formData.failureMode}
                    onChange={(e) =>
                      setFormData({
                        ...formData,
                        failureMode: e.target.value,
                      })
                    }
                  >
                    <MenuItem value="CONTINUE">
                      CONTINUE - Log failure and continue workflow
                    </MenuItem>
                    <MenuItem value="FAIL_ACTIVITY">
                      FAIL_ACTIVITY - Stop workflow on failure
                    </MenuItem>
                  </TextField>
                </Grid>
                <Grid item xs={12}>
                  <TextField
                    label="Condition (Optional)"
                    fullWidth
                    value={formData.condition}
                    onChange={(e) =>
                      setFormData({ ...formData, condition: e.target.value })
                    }
                    helperText="e.g., ${amount > 10000} - Leave empty to always execute"
                  />
                </Grid>
                <Grid item xs={12} md={6}>
                  <FormControlLabel
                    control={
                      <Switch
                        checked={formData.async}
                        onChange={(e) =>
                          setFormData({ ...formData, async: e.target.checked })
                        }
                      />
                    }
                    label="Asynchronous Execution"
                  />
                </Grid>
                <Grid item xs={12} md={6}>
                  <FormControlLabel
                    control={
                      <Switch
                        checked={formData.active}
                        onChange={(e) =>
                          setFormData({ ...formData, active: e.target.checked })
                        }
                      />
                    }
                    label="Active"
                  />
                </Grid>
              </Grid>
            </Box>
          </DialogContent>
          <DialogActions>
            <Button onClick={handleCloseDialog}>Cancel</Button>
            <Button onClick={handleSubmit} variant="contained">
              {editingPolicy ? "Update" : "Create"}
            </Button>
          </DialogActions>
        </Dialog>

        <Dialog
          open={openVersionsDialog}
          onClose={() => setOpenVersionsDialog(false)}
          maxWidth="md"
          fullWidth
        >
          <DialogTitle>
            Policy Versions {selectedPolicy ? `- ${selectedPolicy.id}` : ""}
          </DialogTitle>
          <DialogContent>
            {loadingVersions ? (
              <Typography sx={{ py: 2 }}>Loading versions...</Typography>
            ) : (
              <TableContainer component={Paper} variant="outlined" sx={{ mt: 1 }}>
                <Table size="small">
                  <TableHead>
                    <TableRow>
                      <TableCell>Version</TableCell>
                      <TableCell>Status</TableCell>
                      <TableCell>Service</TableCell>
                      <TableCell>Created By</TableCell>
                      <TableCell>Created At</TableCell>
                      <TableCell>Actions</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {versions.map((versionItem) => (
                      <TableRow key={versionItem.id}>
                        <TableCell>
                          <Chip
                            label={`v${versionItem.version || 1}`}
                            size="small"
                            color="info"
                            variant="outlined"
                          />
                        </TableCell>
                        <TableCell>
                          <Chip
                            label={versionItem.active ? "Active" : "Inactive"}
                            size="small"
                            color={versionItem.active ? "success" : "default"}
                          />
                        </TableCell>
                        <TableCell>{versionItem.serviceName}</TableCell>
                        <TableCell>{versionItem.createdBy || "-"}</TableCell>
                        <TableCell>
                          {versionItem.createdAt
                            ? new Date(versionItem.createdAt).toLocaleString()
                            : "-"}
                        </TableCell>
                        <TableCell>
                          <Button
                            size="small"
                            variant="outlined"
                            startIcon={<RestoreIcon />}
                            disabled={versionItem.active}
                            onClick={() => handleRollback(versionItem.version)}
                          >
                            Rollback to this
                          </Button>
                        </TableCell>
                      </TableRow>
                    ))}
                    {versions.length === 0 && (
                      <TableRow>
                        <TableCell colSpan={6} align="center">
                          No versions found.
                        </TableCell>
                      </TableRow>
                    )}
                  </TableBody>
                </Table>
              </TableContainer>
            )}
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setOpenVersionsDialog(false)}>Close</Button>
          </DialogActions>
        </Dialog>
      </Box>
    </SidebarLayout>
  );
}
