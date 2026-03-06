import { useState, useEffect, useRef } from "react";
import { useAuth } from "../context/AuthContext";
import {
  Container,
  Typography,
  Box,
  Paper,
  Button,
  TextField,
  Alert,
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
  Stack,
} from "@mui/material";
import SaveIcon from "@mui/icons-material/Save";
import CodeIcon from "@mui/icons-material/Code";
import CloudUploadIcon from "@mui/icons-material/CloudUpload";
import SidebarLayout from "../components/SidebarLayout";
import BpmnModeler from "bpmn-js/lib/Modeler";
import { workflowService } from "../services/workflowService";
import "bpmn-js/dist/assets/diagram-js.css";
import "bpmn-js/dist/assets/bpmn-font/css/bpmn-embedded.css";

const initialDiagram = `<?xml version="1.0" encoding="UTF-8"?>
<definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
             xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
             xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
             xmlns:omgdc="http://www.omg.org/spec/DD/20100524/DC"
             xmlns:omgdi="http://www.omg.org/spec/DD/20100524/DI"
             targetNamespace="http://www.flowable.org/processdef"
             id="definitions">
  <process id="process_1" name="New Process" isExecutable="true">
    <startEvent id="startEvent1" name="Start"/>
    <endEvent id="endEvent1" name="End"/>
    <sequenceFlow id="flow1" sourceRef="startEvent1" targetRef="endEvent1"/>
  </process>
  <bpmndi:BPMNDiagram id="BPMNDiagram_1">
    <bpmndi:BPMNPlane id="BPMNPlane_1" bpmnElement="process_1">
      <bpmndi:BPMNShape id="shape_startEvent1" bpmnElement="startEvent1">
        <omgdc:Bounds x="173" y="102" width="36" height="36"/>
      </bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="shape_endEvent1" bpmnElement="endEvent1">
        <omgdc:Bounds x="450" y="102" width="36" height="36"/>
      </bpmndi:BPMNShape>
      <bpmndi:BPMNEdge id="edge_flow1" bpmnElement="flow1">
        <omgdi:waypoint x="209" y="120"/>
        <omgdi:waypoint x="450" y="120"/>
      </bpmndi:BPMNEdge>
    </bpmndi:BPMNPlane>
  </bpmndi:BPMNDiagram>
</definitions>`;

export default function BpmnDesigner() {
  const { user } = useAuth();
  const containerRef = useRef(null);
  const modelerRef = useRef(null);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [xmlDialogOpen, setXmlDialogOpen] = useState(false);
  const [deployDialogOpen, setDeployDialogOpen] = useState(false);
  const [currentXml, setCurrentXml] = useState("");
  const [deploymentData, setDeploymentData] = useState({
    processName: "",
    category: "default",
  });

  useEffect(() => {
    if (!containerRef.current || modelerRef.current) return;

    const modeler = new BpmnModeler({
      container: containerRef.current,
      keyboard: {
        bindTo: document,
      },
    });

    modelerRef.current = modeler;

    modeler
      .importXML(initialDiagram)
      .then(() => {
        const canvas = modeler.get("canvas");
        canvas.zoom("fit-viewport");
      })
      .catch((err) => {
        setError("Failed to load initial diagram: " + err.message);
      });

    return () => {
      modeler.destroy();
      modelerRef.current = null;
    };
  }, []);

  const handleViewXml = async () => {
    try {
      const { xml } = await modelerRef.current.saveXML({ format: true });
      setCurrentXml(xml);
      setXmlDialogOpen(true);
      setError("");
    } catch (err) {
      setError("Failed to generate XML: " + err.message);
    }
  };

  const handlePrepareDeployment = async () => {
    try {
      const { xml } = await modelerRef.current.saveXML({ format: true });
      setCurrentXml(xml);

      // Try to extract process name from XML
      const match = xml.match(/name="([^"]+)"/);
      if (match && match[1] !== "New Process") {
        setDeploymentData({ ...deploymentData, processName: match[1] });
      }

      setDeployDialogOpen(true);
      setError("");
    } catch (err) {
      setError("Failed to prepare deployment: " + err.message);
    }
  };

  const handleDeploy = async () => {
    try {
      const response = await workflowService.deployProcess(user.tenantId, {
        processName: deploymentData.processName,
        category: deploymentData.category,
        bpmnXml: currentXml,
      });

      setSuccess(
        `Successfully deployed: ${response.processDefinitionKey} (v${response.version})`
      );
      setDeployDialogOpen(false);
      setDeploymentData({ processName: "", category: "default" });
      setError("");

      // Clear success message after 5 seconds
      setTimeout(() => setSuccess(""), 5000);
    } catch (err) {
      setError(err.response?.data?.message || "Failed to deploy process");
    }
  };

  const handleSaveXml = () => {
    const blob = new Blob([currentXml], { type: "text/xml" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = `${deploymentData.processName || "process"}.bpmn20.xml`;
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleLoadXml = (event) => {
    const file = event.target.files[0];
    if (!file) return;

    const reader = new FileReader();
    reader.onload = (e) => {
      const xml = e.target.result;
      modelerRef.current
        .importXML(xml)
        .then(() => {
          const canvas = modelerRef.current.get("canvas");
          canvas.zoom("fit-viewport");
          setSuccess("BPMN diagram loaded successfully");
          setTimeout(() => setSuccess(""), 3000);
        })
        .catch((err) => {
          setError("Failed to load diagram: " + err.message);
        });
    };
    reader.readAsText(file);
    event.target.value = null;
  };

  return (
    <SidebarLayout>
      <Box
        sx={{
          p: 2,
          height: "calc(100vh - 40px)",
          display: "flex",
          flexDirection: "column",
        }}
      >
        <Box
          sx={{
            mb: 2,
            display: "flex",
            justifyContent: "space-between",
            alignItems: "center",
          }}
        >
          <Typography variant="h4" component="h1">
            BPMN Designer
          </Typography>
          <Stack direction="row" spacing={1}>
            <Button component="label" variant="outlined" size="small">
              Load File
              <input
                type="file"
                hidden
                accept=".bpmn,.xml"
                onChange={handleLoadXml}
              />
            </Button>
            <Button
              variant="outlined"
              startIcon={<SaveIcon />}
              onClick={handleViewXml}
              size="small"
            >
              Save as File
            </Button>
            <Button
              variant="outlined"
              startIcon={<CodeIcon />}
              onClick={handleViewXml}
              size="small"
            >
              View XML
            </Button>
            <Button
              variant="contained"
              startIcon={<CloudUploadIcon />}
              onClick={handlePrepareDeployment}
              size="small"
            >
              Deploy
            </Button>
          </Stack>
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

        <Paper
          ref={containerRef}
          sx={{
            height: "calc(100vh - 250px)",
            minHeight: "500px",
            border: "1px solid #ddd",
            "& .djs-container": {
              backgroundColor: "#fafafa",
            },
          }}
        />

        {/* View/Save XML Dialog */}
        <Dialog
          open={xmlDialogOpen}
          onClose={() => setXmlDialogOpen(false)}
          maxWidth="md"
          fullWidth
        >
          <DialogTitle>BPMN XML</DialogTitle>
          <DialogContent>
            <TextField
              multiline
              fullWidth
              rows={20}
              value={currentXml}
              variant="outlined"
              sx={{
                fontFamily: "monospace",
                fontSize: "12px",
                "& textarea": {
                  fontFamily: "monospace",
                },
              }}
              InputProps={{
                readOnly: true,
              }}
            />
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setXmlDialogOpen(false)}>Close</Button>
            <Button
              onClick={handleSaveXml}
              variant="contained"
              startIcon={<SaveIcon />}
            >
              Download XML
            </Button>
          </DialogActions>
        </Dialog>

        {/* Deploy Dialog with XML Preview */}
        <Dialog
          open={deployDialogOpen}
          onClose={() => setDeployDialogOpen(false)}
          maxWidth="md"
          fullWidth
        >
          <DialogTitle>Deploy BPMN Process</DialogTitle>
          <DialogContent>
            <TextField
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
              helperText="Name for this deployment"
              sx={{ mb: 2 }}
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
              helperText="Optional category for grouping"
              sx={{ mb: 3 }}
            />

            <Typography variant="subtitle2" color="text.secondary" gutterBottom>
              XML Preview (Review before deployment):
            </Typography>
            <TextField
              multiline
              fullWidth
              rows={15}
              value={currentXml}
              variant="outlined"
              sx={{
                fontFamily: "monospace",
                fontSize: "11px",
                "& textarea": {
                  fontFamily: "monospace",
                },
              }}
              InputProps={{
                readOnly: true,
              }}
            />
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setDeployDialogOpen(false)}>Cancel</Button>
            <Button
              onClick={handleDeploy}
              variant="contained"
              disabled={!deploymentData.processName}
              startIcon={<CloudUploadIcon />}
            >
              Deploy to Tenant
            </Button>
          </DialogActions>
        </Dialog>
      </Box>
    </SidebarLayout>
  );
}
