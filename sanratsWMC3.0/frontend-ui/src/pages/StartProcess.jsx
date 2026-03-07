import { useState, useEffect } from "react";
import { useSearchParams } from "react-router-dom";
import {
  Container,
  Typography,
  Box,
  Paper,
  TextField,
  Button,
  Alert,
  Card,
  CardContent,
  Grid,
  FormControl,
  InputLabel,
  Select,
  MenuItem,
  IconButton,
  Divider,
  Chip,
  Tabs,
  Tab,
  ToggleButtonGroup,
  ToggleButton,
} from "@mui/material";
import PlayArrowIcon from "@mui/icons-material/PlayArrow";
import AddIcon from "@mui/icons-material/Add";
import DeleteIcon from "@mui/icons-material/Delete";
import RefreshIcon from "@mui/icons-material/Refresh";
import SidebarLayout from "../components/SidebarLayout";
import { workflowService } from "../services/workflowService";
import { useAuth } from "../context/AuthContext";

export default function StartProcess() {
  const { user } = useAuth();
  const [searchParams] = useSearchParams();
  const [processes, setProcesses] = useState([]);
  const [selectedProcess, setSelectedProcess] = useState("");
  const [businessKey, setBusinessKey] = useState("");
  const [variables, setVariables] = useState([{ key: "", value: "" }]);
  const [jsonMode, setJsonMode] = useState(false);
  const [jsonVariables, setJsonVariables] = useState(
    '{\n  "tenantId": "tenant01",\n  "amount": 1500,\n  "department": "IT",\n  "requestType": "purchase"\n}'
  );
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [instanceDetails, setInstanceDetails] = useState(null);

  useEffect(() => {
    loadProcesses();
  }, []);

  const loadProcesses = async () => {
    try {
      const data = await workflowService.listProcesses(user.tenantId);
      setProcesses(data);

      // Pre-select process if passed in URL
      const processParam = searchParams.get("process");
      if (
        processParam &&
        data.find((p) => p.processDefinitionKey === processParam)
      ) {
        setSelectedProcess(processParam);
      }
    } catch (err) {
      setError("Failed to load processes");
    }
  };

  const handleAddVariable = () => {
    setVariables([...variables, { key: "", value: "" }]);
  };

  const handleRemoveVariable = (index) => {
    setVariables(variables.filter((_, i) => i !== index));
  };

  const handleVariableChange = (index, field, value) => {
    const updated = [...variables];
    updated[index][field] = value;
    setVariables(updated);
  };

  const handleStartProcess = async () => {
    if (!selectedProcess) {
      setError("Please select a process");
      return;
    }

    setLoading(true);
    setError("");
    setSuccess("");
    setInstanceDetails(null);

    try {
      // Convert variables based on mode
      let varsObject = {};

      if (jsonMode) {
        // Parse JSON input
        try {
          varsObject = JSON.parse(jsonVariables);
        } catch (err) {
          setError("Invalid JSON: " + err.message);
          setLoading(false);
          return;
        }
      } else {
        // Convert variables array to object
        variables.forEach((v) => {
          if (v.key.trim()) {
            // Try to parse as JSON for complex values
            try {
              varsObject[v.key] = JSON.parse(v.value);
            } catch {
              // If not valid JSON, use as string
              varsObject[v.key] = v.value;
            }
          }
        });
      }

      const response = await workflowService.startProcess(user.tenantId, {
        processDefinitionKey: selectedProcess,
        businessKey: businessKey.trim() || undefined,
        variables: varsObject,
      });

      setSuccess(`Process instance started successfully!`);
      setInstanceDetails(response);

      // Clear form
      setBusinessKey("");
      setVariables([{ key: "", value: "" }]);
    } catch (err) {
      setError(
        err.response?.data?.message || err.message || "Failed to start process"
      );
    } finally {
      setLoading(false);
    }
  };

  const selectedProcessInfo = processes.find(
    (p) => p.processDefinitionKey === selectedProcess
  );

  return (
    <SidebarLayout>
      <Box sx={{ p: 4 }}>
        <Box sx={{ mb: 3 }}>
          <Typography variant="h4" component="h1" gutterBottom>
            ▶️ Start Process Instance
          </Typography>
          <Typography variant="body2" color="textSecondary">
            Start a new workflow instance from deployed processes
          </Typography>
        </Box>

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

        <Grid container spacing={3}>
          {/* Start Process Form */}
          <Grid item xs={12} md={8}>
            <Card>
              <CardContent>
                <Box
                  sx={{
                    display: "flex",
                    justifyContent: "space-between",
                    mb: 3,
                  }}
                >
                  <Typography variant="h6">Process Configuration</Typography>
                  <IconButton onClick={loadProcesses} size="small">
                    <RefreshIcon />
                  </IconButton>
                </Box>
                <Divider sx={{ mb: 3 }} />

                <FormControl fullWidth sx={{ mb: 3 }}>
                  <InputLabel>Select Process *</InputLabel>
                  <Select
                    value={selectedProcess}
                    onChange={(e) => setSelectedProcess(e.target.value)}
                    label="Select Process *"
                  >
                    {processes.map((process) => (
                      <MenuItem
                        key={process.processDefinitionKey}
                        value={process.processDefinitionKey}
                      >
                        {process.processDefinitionKey} (v{process.version}) -{" "}
                        {process.processName || "Unnamed"}
                      </MenuItem>
                    ))}
                  </Select>
                </FormControl>

                {selectedProcessInfo && (
                  <Alert severity="info" sx={{ mb: 3 }}>
                    <strong>Selected:</strong>{" "}
                    {selectedProcessInfo.processDefinitionKey}
                    {selectedProcessInfo.processName &&
                      ` - ${selectedProcessInfo.processName}`}
                    <br />
                    <strong>Version:</strong> {selectedProcessInfo.version}
                  </Alert>
                )}

                <TextField
                  fullWidth
                  label="Business Key (Optional)"
                  value={businessKey}
                  onChange={(e) => setBusinessKey(e.target.value)}
                  placeholder="e.g., ORDER-12345"
                  sx={{ mb: 3 }}
                  helperText="Unique identifier for this process instance"
                />

                <Box sx={{ mb: 2 }}>
                  <Box
                    sx={{
                      display: "flex",
                      justifyContent: "space-between",
                      mb: 2,
                      alignItems: "center",
                    }}
                  >
                    <Typography variant="h6">Process Variables</Typography>
                    <ToggleButtonGroup
                      value={jsonMode ? "json" : "form"}
                      exclusive
                      onChange={(e, newMode) => {
                        if (newMode !== null) {
                          setJsonMode(newMode === "json");
                        }
                      }}
                      size="small"
                    >
                      <ToggleButton value="form">Form</ToggleButton>
                      <ToggleButton value="json">JSON</ToggleButton>
                    </ToggleButtonGroup>
                  </Box>
                  <Divider sx={{ mb: 2 }} />

                  {jsonMode ? (
                    <TextField
                      fullWidth
                      multiline
                      rows={12}
                      value={jsonVariables}
                      onChange={(e) => setJsonVariables(e.target.value)}
                      placeholder='{\n  "tenantId": "tenant01",\n  "amount": 1500,\n  "department": "IT"\n}'
                      helperText="Paste your variables as JSON object"
                      sx={{ fontFamily: "monospace", mb: 2 }}
                    />
                  ) : (
                    <>
                      <Box
                        sx={{
                          display: "flex",
                          justifyContent: "flex-end",
                          mb: 2,
                        }}
                      >
                        <Button
                          size="small"
                          startIcon={<AddIcon />}
                          onClick={handleAddVariable}
                        >
                          Add Variable
                        </Button>
                      </Box>
                      {variables.map((variable, index) => (
                        <Box
                          key={index}
                          sx={{
                            display: "flex",
                            gap: 2,
                            mb: 2,
                            alignItems: "center",
                          }}
                        >
                          <TextField
                            label="Variable Name"
                            value={variable.key}
                            onChange={(e) =>
                              handleVariableChange(index, "key", e.target.value)
                            }
                            placeholder="e.g., amount"
                            sx={{ flex: 1 }}
                          />
                          <TextField
                            label="Variable Value"
                            value={variable.value}
                            onChange={(e) =>
                              handleVariableChange(
                                index,
                                "value",
                                e.target.value
                              )
                            }
                            placeholder='e.g., 1000 or {"type":"premium"}'
                            sx={{ flex: 2 }}
                          />
                          {variables.length > 1 && (
                            <IconButton
                              onClick={() => handleRemoveVariable(index)}
                              color="error"
                            >
                              <DeleteIcon />
                            </IconButton>
                          )}
                        </Box>
                      ))}
                    </>
                  )}
                </Box>

                <Button
                  fullWidth
                  variant="contained"
                  size="large"
                  startIcon={<PlayArrowIcon />}
                  onClick={handleStartProcess}
                  disabled={loading || !selectedProcess}
                >
                  {loading ? "Starting..." : "Start Process Instance"}
                </Button>
              </CardContent>
            </Card>

            {/* Instance Details */}
            {instanceDetails && (
              <>
                <Card sx={{ mt: 3, bgcolor: "#f0f9ff" }}>
                  <CardContent>
                    <Typography variant="h6" gutterBottom color="success.main">
                      ✅ Process Instance Created
                    </Typography>
                    <Divider sx={{ my: 2 }} />

                    <Grid container spacing={2}>
                      <Grid item xs={12} sm={6}>
                        <Typography variant="caption" color="textSecondary">
                          Instance ID
                        </Typography>
                        <Typography
                          variant="body2"
                          fontWeight="bold"
                          sx={{ wordBreak: "break-all" }}
                        >
                          {instanceDetails.processInstanceId}
                        </Typography>
                      </Grid>
                      <Grid item xs={12} sm={6}>
                        <Typography variant="caption" color="textSecondary">
                          Process Key
                        </Typography>
                        <Typography variant="body2" fontWeight="bold">
                          {instanceDetails.processDefinitionKey}
                        </Typography>
                      </Grid>
                      {instanceDetails.businessKey && (
                        <Grid item xs={12} sm={6}>
                          <Typography variant="caption" color="textSecondary">
                            Business Key
                          </Typography>
                          <Typography variant="body2" fontWeight="bold">
                            {instanceDetails.businessKey}
                          </Typography>
                        </Grid>
                      )}
                      <Grid item xs={12} sm={6}>
                        <Typography variant="caption" color="textSecondary">
                          Status
                        </Typography>
                        <Typography variant="body2">
                          <Chip label="Started" color="success" size="small" />
                        </Typography>
                      </Grid>
                    </Grid>
                  </CardContent>
                </Card>

                <Alert severity="info" sx={{ mt: 2 }}>
                  <Typography variant="body2" fontWeight="bold">
                    ⚠️ Note: Process started successfully
                  </Typography>
                  <Typography variant="caption">
                    If this process has async tasks or user tasks, check the
                    "Tasks" page to complete them. If you don't see tasks
                    appearing, the process may have failed due to missing
                    variables or errors in delegates. Check backend logs for
                    details: <code>docker logs workflow-engine --tail 50</code>
                  </Typography>
                </Alert>
              </>
            )}
          </Grid>

          {/* Help Card */}
          <Grid item xs={12} md={4}>
            <Card sx={{ mb: 2 }}>
              <CardContent>
                <Typography variant="h6" gutterBottom>
                  ℹ️ How to Start
                </Typography>
                <Divider sx={{ mb: 2 }} />

                <Typography variant="body2" paragraph>
                  <strong>1. Select Process</strong>
                  <br />
                  Choose a deployed process from the dropdown
                </Typography>

                <Typography variant="body2" paragraph>
                  <strong>2. Add Business Key (Optional)</strong>
                  <br />A unique identifier for tracking this instance
                </Typography>

                <Typography variant="body2" paragraph>
                  <strong>3. Set Variables</strong>
                  <br />
                  Add process variables that your workflow needs
                </Typography>

                <Typography variant="body2">
                  <strong>4. Start Instance</strong>
                  <br />
                  Click the button to start the workflow
                </Typography>
              </CardContent>
            </Card>

            <Card>
              <CardContent>
                <Typography variant="h6" gutterBottom>
                  💡 Variable Tips
                </Typography>
                <Divider sx={{ mb: 2 }} />

                <Typography variant="caption" display="block" paragraph>
                  <strong>String:</strong> requestType
                  <br />
                  Value: <code>urgent</code>
                </Typography>

                <Typography variant="caption" display="block" paragraph>
                  <strong>Number:</strong> amount
                  <br />
                  Value: <code>1000</code>
                </Typography>

                <Typography variant="caption" display="block" paragraph>
                  <strong>Boolean:</strong> approved
                  <br />
                  Value: <code>true</code> or <code>false</code>
                </Typography>

                <Typography variant="caption" display="block">
                  <strong>JSON Object:</strong> customer
                  <br />
                  Value: <code>{`{"name":"John","age":30}`}</code>
                </Typography>
              </CardContent>
            </Card>
          </Grid>
        </Grid>
      </Box>
    </SidebarLayout>
  );
}
