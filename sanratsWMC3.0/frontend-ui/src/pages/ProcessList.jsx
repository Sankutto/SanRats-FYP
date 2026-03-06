import { useState, useEffect } from "react";
import {
  Container,
  Typography,
  Box,
  Paper,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Button,
  Chip,
  IconButton,
  Alert,
} from "@mui/material";
import RefreshIcon from "@mui/icons-material/Refresh";
import AddIcon from "@mui/icons-material/Add";
import PlayArrowIcon from "@mui/icons-material/PlayArrow";
import { useNavigate } from "react-router-dom";
import SidebarLayout from "../components/SidebarLayout";
import { workflowService } from "../services/workflowService";
import { useAuth } from "../context/AuthContext";

export default function ProcessList() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [processes, setProcesses] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    loadProcesses();
  }, []);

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

  return (
    <SidebarLayout>
      <Box sx={{ p: 4 }}>
        <Box sx={{ display: "flex", justifyContent: "space-between", mb: 3 }}>
          <Box>
            <Typography variant="h4" component="h1" gutterBottom>
              📋 Deployed Processes
            </Typography>
            <Typography variant="body2" color="textSecondary">
              Manage workflow processes for tenant: {user.tenantId}
            </Typography>
          </Box>
          <Box>
            <IconButton
              onClick={loadProcesses}
              disabled={loading}
              sx={{ mr: 1 }}
            >
              <RefreshIcon />
            </IconButton>
            <Button
              variant="outlined"
              startIcon={<PlayArrowIcon />}
              onClick={() => navigate("/start-process")}
              sx={{ mr: 1 }}
            >
              Start Instance
            </Button>
            <Button
              variant="contained"
              startIcon={<AddIcon />}
              onClick={() => navigate("/deploy")}
            >
              Deploy New Process
            </Button>
          </Box>
        </Box>

        {error && (
          <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError("")}>
            {error}
          </Alert>
        )}

        <TableContainer component={Paper}>
          <Table>
            <TableHead>
              <TableRow>
                <TableCell>Process Key</TableCell>
                <TableCell>Name</TableCell>
                <TableCell>Version</TableCell>
                <TableCell>Category</TableCell>
                <TableCell>Deployment Time</TableCell>
                <TableCell align="right">Actions</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {processes.map((process) => (
                <TableRow key={process.deploymentId}>
                  <TableCell>
                    <Typography variant="body1" fontWeight="bold">
                      {process.processDefinitionKey}
                    </Typography>
                    <Typography variant="caption" color="textSecondary">
                      ID: {process.processDefinitionId}
                    </Typography>
                  </TableCell>
                  <TableCell>{process.processDefinitionName || "-"}</TableCell>
                  <TableCell>
                    <Chip
                      label={`v${process.version}`}
                      size="small"
                      color="primary"
                    />
                  </TableCell>
                  <TableCell>
                    {process.category ? (
                      <Chip
                        label={process.category}
                        size="small"
                        variant="outlined"
                      />
                    ) : (
                      "-"
                    )}
                  </TableCell>
                  <TableCell>
                    {process.deploymentTime
                      ? new Date(process.deploymentTime).toLocaleString()
                      : "-"}
                  </TableCell>
                  <TableCell align="right">
                    <Button
                      variant="contained"
                      size="small"
                      startIcon={<PlayArrowIcon />}
                      onClick={() =>
                        navigate(
                          `/start-process?process=${process.processDefinitionKey}`
                        )
                      }
                    >
                      Start
                    </Button>
                  </TableCell>
                </TableRow>
              ))}
              {processes.length === 0 && !loading && (
                <TableRow>
                  <TableCell colSpan={6} align="center">
                    <Typography color="textSecondary" sx={{ py: 4 }}>
                      No processes deployed yet. Click "Deploy New Process" to
                      get started.
                    </Typography>
                  </TableCell>
                </TableRow>
              )}
            </TableBody>
          </Table>
        </TableContainer>
      </Box>
    </SidebarLayout>
  );
}
