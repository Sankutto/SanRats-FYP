import { useState } from "react";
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
  Chip,
  Divider,
  Tab,
  Tabs,
} from "@mui/material";
import CloudUploadIcon from "@mui/icons-material/CloudUpload";
import CodeIcon from "@mui/icons-material/Code";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import UploadFileIcon from "@mui/icons-material/UploadFile";
import SidebarLayout from "../components/SidebarLayout";
import { workflowService } from "../services/workflowService";
import { useAuth } from "../context/AuthContext";

export default function DeployBPMN() {
  const { user } = useAuth();
  const [tabIndex, setTabIndex] = useState(0);

  // File upload state
  const [selectedFile, setSelectedFile] = useState(null);

  // XML paste state
  const [processName, setProcessName] = useState("");
  const [bpmnXml, setBpmnXml] = useState("");
  const [category, setCategory] = useState("");

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [deploymentResult, setDeploymentResult] = useState(null);

  const handleFileSelect = (event) => {
    const file = event.target.files[0];
    if (file) {
      setSelectedFile(file);
      setError("");
    }
  };

  const handleFileUpload = async () => {
    if (!selectedFile) {
      setError("Please select a BPMN file");
      return;
    }

    setLoading(true);
    setError("");
    setSuccess("");
    setDeploymentResult(null);

    try {
      // SUPER_ADMIN deploys to all tenants (*), others deploy to their own tenant
      const deployTenantId = user.role === "SUPER_ADMIN" ? "*" : user.tenantId;

      const response = await workflowService.uploadBpmnFile(
        selectedFile,
        deployTenantId,
        user.email
      );

      setDeploymentResult(response);
      setSuccess(
        `Successfully deployed: ${response.processName} (v${response.version})`
      );
      setSelectedFile(null);

      // Reset file input
      const fileInput = document.getElementById("bpmn-file-upload");
      if (fileInput) fileInput.value = "";
    } catch (err) {
      let errorMessage = "Failed to upload BPMN file";
      if (err.response?.data?.message) {
        errorMessage = err.response.data.message;
      } else if (err.message) {
        errorMessage = err.message;
      }
      setError(errorMessage);
    } finally {
      setLoading(false);
    }
  };

  const handleXmlDeploy = async () => {
    if (!bpmnXml.trim()) {
      setError("BPMN XML is required");
      return;
    }

    setLoading(true);
    setError("");
    setSuccess("");
    setDeploymentResult(null);

    try {
      // SUPER_ADMIN deploys to all tenants (*), others deploy to their own tenant
      const deployTenantId = user.role === "SUPER_ADMIN" ? "*" : user.tenantId;

      const response = await workflowService.uploadBpmnXml(
        bpmnXml.trim(),
        deployTenantId,
        user.email
      );

      setDeploymentResult(response);
      setSuccess(
        `Successfully deployed: ${response.processName} (v${response.version})`
      );

      // Clear form
      setBpmnXml("");
      setProcessName("");
      setCategory("");
    } catch (err) {
      let errorMessage = "Failed to deploy BPMN process";
      if (err.response?.data?.message) {
        errorMessage = err.response.data.message;
      } else if (err.message) {
        errorMessage = err.message;
      }
      setError(errorMessage);
    } finally {
      setLoading(false);
    }
  };

  const handlePasteExample = () => {
    const exampleBpmn = `<?xml version="1.0" encoding="UTF-8"?>
<definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
             xmlns:flowable="http://flowable.org/bpmn"
             targetNamespace="http://www.flowable.org/processdef">

  <process id="exampleProcess" name="Example Process" isExecutable="true">
    
    <startEvent id="start" name="Start" />
    
    <sequenceFlow sourceRef="start" targetRef="taskA" />
    
    <userTask id="taskA" name="Review Request" />
    
    <sequenceFlow sourceRef="taskA" targetRef="gateway1" />
    
    <exclusiveGateway id="gateway1" name="Approved?" />
    
    <sequenceFlow sourceRef="gateway1" targetRef="endApproved">
      <conditionExpression>\${approved == true}</conditionExpression>
    </sequenceFlow>
    
    <sequenceFlow sourceRef="gateway1" targetRef="endRejected">
      <conditionExpression>\${approved == false}</conditionExpression>
    </sequenceFlow>
    
    <endEvent id="endApproved" name="Approved" />
    <endEvent id="endRejected" name="Rejected" />
    
  </process>

</definitions>`;
    setBpmnXml(exampleBpmn);
  };

  return (
    <SidebarLayout>
      <Box sx={{ p: 4 }}>
        <Box sx={{ mb: 3 }}>
          <Typography variant="h4" component="h1" gutterBottom>
            📦 Deploy BPMN Process
          </Typography>
          <Typography variant="body2" color="textSecondary">
            Upload BPMN file or paste BPMN 2.0 XML to deploy a workflow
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

        {deploymentResult && (
          <Alert severity="info" sx={{ mb: 2 }}>
            <Typography variant="subtitle2" gutterBottom>
              ✅ Deployment Details:
            </Typography>
            <Typography variant="body2">
              <strong>Process Key:</strong> {deploymentResult.processKey}
            </Typography>
            <Typography variant="body2">
              <strong>Process Name:</strong> {deploymentResult.processName}
            </Typography>
            <Typography variant="body2">
              <strong>Version:</strong> {deploymentResult.version}
            </Typography>
            <Typography variant="body2">
              <strong>Tenant:</strong> {deploymentResult.tenantId}
            </Typography>
            <Typography variant="body2">
              <strong>Definition ID:</strong>{" "}
              {deploymentResult.processDefinitionId}
            </Typography>
          </Alert>
        )}

        <Grid container spacing={3}>
          {/* Deployment Form */}
          <Grid item xs={12} md={8}>
            <Card>
              <CardContent>
                <Tabs
                  value={tabIndex}
                  onChange={(e, newValue) => setTabIndex(newValue)}
                  sx={{ mb: 3, borderBottom: 1, borderColor: "divider" }}
                >
                  <Tab
                    icon={<UploadFileIcon />}
                    label="Upload File"
                    iconPosition="start"
                  />
                  <Tab
                    icon={<CodeIcon />}
                    label="Paste XML"
                    iconPosition="start"
                  />
                </Tabs>

                {/* Tab 0: File Upload */}
                {tabIndex === 0 && (
                  <Box>
                    <Typography variant="h6" gutterBottom>
                      Upload BPMN File
                    </Typography>
                    <Divider sx={{ mb: 3 }} />

                    <Box sx={{ mb: 3 }}>
                      <input
                        accept=".bpmn,.bpmn20.xml,.xml"
                        style={{ display: "none" }}
                        id="bpmn-file-upload"
                        type="file"
                        onChange={handleFileSelect}
                      />
                      <label htmlFor="bpmn-file-upload">
                        <Button
                          variant="outlined"
                          component="span"
                          startIcon={<UploadFileIcon />}
                          fullWidth
                          sx={{ mb: 2, py: 2 }}
                        >
                          Choose BPMN File (.bpmn, .xml)
                        </Button>
                      </label>

                      {selectedFile && (
                        <Alert severity="info" sx={{ mb: 2 }}>
                          <Typography variant="body2">
                            <strong>Selected:</strong> {selectedFile.name} (
                            {(selectedFile.size / 1024).toFixed(2)} KB)
                          </Typography>
                        </Alert>
                      )}
                    </Box>

                    <Button
                      variant="contained"
                      size="large"
                      fullWidth
                      startIcon={loading ? null : <CloudUploadIcon />}
                      onClick={handleFileUpload}
                      disabled={loading || !selectedFile}
                    >
                      {loading ? "Uploading..." : "Upload & Deploy"}
                    </Button>
                  </Box>
                )}

                {/* Tab 1: XML Paste */}
                {tabIndex === 1 && (
                  <Box>
                    <Typography variant="h6" gutterBottom>
                      Paste BPMN XML
                    </Typography>
                    <Divider sx={{ mb: 3 }} />

                    <TextField
                      fullWidth
                      multiline
                      rows={18}
                      label="BPMN XML *"
                      value={bpmnXml}
                      onChange={(e) => setBpmnXml(e.target.value)}
                      placeholder="Paste your BPMN 2.0 XML here..."
                      sx={{ mb: 2, fontFamily: "monospace" }}
                      helperText="Paste complete BPMN 2.0 XML definition"
                    />

                    <Box
                      sx={{
                        display: "flex",
                        gap: 2,
                        justifyContent: "space-between",
                      }}
                    >
                      <Button
                        variant="outlined"
                        onClick={handlePasteExample}
                        disabled={loading}
                      >
                        Paste Example
                      </Button>

                      <Button
                        variant="contained"
                        size="large"
                        startIcon={loading ? null : <CloudUploadIcon />}
                        onClick={handleXmlDeploy}
                        disabled={loading || !bpmnXml}
                      >
                        {loading ? "Deploying..." : "Deploy Process"}
                      </Button>
                    </Box>
                  </Box>
                )}
              </CardContent>
            </Card>
          </Grid>

          {/* Help Card */}
          <Grid item xs={12} md={4}>
            <Card sx={{ mb: 2 }}>
              <CardContent>
                <Typography variant="h6" gutterBottom>
                  ℹ️ How It Works
                </Typography>
                <Divider sx={{ mb: 2 }} />

                <Typography variant="body2" paragraph>
                  <strong>Option 1: Upload File</strong>
                  <br />
                  Select a .bpmn or .xml file from your computer and upload it
                  directly.
                </Typography>

                <Typography variant="body2" paragraph>
                  <strong>Option 2: Paste XML</strong>
                  <br />
                  Copy the BPMN 2.0 XML content and paste it into the editor.
                </Typography>

                <Typography variant="body2" paragraph>
                  <strong>After Deployment</strong>
                  <br />
                  Use the process key to start workflow instances from the Start
                  Process page.
                </Typography>
              </CardContent>
            </Card>

            <Card sx={{ mb: 2 }}>
              <CardContent>
                <Typography variant="h6" gutterBottom>
                  📋 Supported Elements
                </Typography>
                <Divider sx={{ mb: 2 }} />

                <Box sx={{ mb: 1 }}>
                  <Chip
                    label="Start Event"
                    size="small"
                    color="success"
                    variant="outlined"
                    sx={{ mr: 1, mb: 1 }}
                  />
                  <Chip
                    label="End Event"
                    size="small"
                    color="error"
                    variant="outlined"
                    sx={{ mr: 1, mb: 1 }}
                  />
                  <Chip
                    label="User Task"
                    size="small"
                    color="primary"
                    variant="outlined"
                    sx={{ mr: 1, mb: 1 }}
                  />
                  <Chip
                    label="Service Task"
                    size="small"
                    color="primary"
                    variant="outlined"
                    sx={{ mr: 1, mb: 1 }}
                  />
                  <Chip
                    label="Receive Task"
                    size="small"
                    color="primary"
                    variant="outlined"
                    sx={{ mr: 1, mb: 1 }}
                  />
                  <Chip
                    label="Gateway"
                    size="small"
                    color="warning"
                    variant="outlined"
                    sx={{ mr: 1, mb: 1 }}
                  />
                  <Chip
                    label="Sequence Flow"
                    size="small"
                    color="info"
                    variant="outlined"
                    sx={{ mb: 1 }}
                  />
                </Box>
              </CardContent>
            </Card>

            <Card>
              <CardContent>
                <Typography variant="h6" gutterBottom>
                  🎯 Example Workflow
                </Typography>
                <Divider sx={{ mb: 2 }} />

                <Typography
                  variant="caption"
                  color="textSecondary"
                  component="div"
                >
                  Click "Paste Example" to see a sample approval workflow with:
                </Typography>
                <Box component="ul" sx={{ mt: 1, pl: 2, fontSize: "0.875rem" }}>
                  <li>Start event</li>
                  <li>User task (Review Request)</li>
                  <li>Exclusive gateway (Approved?)</li>
                  <li>Conditional flows</li>
                  <li>Two end events (Approved/Rejected)</li>
                </Box>
              </CardContent>
            </Card>
          </Grid>
        </Grid>
      </Box>
    </SidebarLayout>
  );
}
