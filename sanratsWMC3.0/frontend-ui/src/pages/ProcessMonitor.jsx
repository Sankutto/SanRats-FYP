import { useState, useEffect } from "react";
import { useNavigate } from "react-router-dom";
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
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
  Grid,
  Card,
  CardContent,
  Divider,
  Tab,
  Tabs,
} from "@mui/material";
import {
  Timeline,
  TimelineItem,
  TimelineSeparator,
  TimelineConnector,
  TimelineContent,
  TimelineDot,
  TimelineOppositeContent,
} from "@mui/lab";
import RefreshIcon from "@mui/icons-material/Refresh";
import VisibilityIcon from "@mui/icons-material/Visibility";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import PendingIcon from "@mui/icons-material/Pending";
import ErrorIcon from "@mui/icons-material/Error";
import PlayCircleIcon from "@mui/icons-material/PlayCircle";
import StopCircleIcon from "@mui/icons-material/StopCircle";
import SidebarLayout from "../components/SidebarLayout";
import { workflowService } from "../services/workflowService";
import { useAuth } from "../context/AuthContext";

export default function ProcessMonitor() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [instances, setInstances] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [selectedInstance, setSelectedInstance] = useState(null);
  const [instanceDetails, setInstanceDetails] = useState(null);
  const [detailsOpen, setDetailsOpen] = useState(false);
  const [tabValue, setTabValue] = useState(0); // 0=all, 1=running, 2=completed

  useEffect(() => {
    loadInstances();
    const interval = setInterval(loadInstances, 10000); // Auto-refresh every 10s
    return () => clearInterval(interval);
  }, [tabValue]);

  const loadInstances = async () => {
    setLoading(true);
    try {
      const statusFilter =
        tabValue === 1 ? "running" : tabValue === 2 ? "completed" : null;
      const data = await workflowService.getProcessInstances(
        user.tenantId,
        statusFilter
      );
      setInstances(data);
      setError("");
    } catch (err) {
      setError("Failed to load process instances");
    } finally {
      setLoading(false);
    }
  };

  const handleViewDetails = async (instanceId) => {
    try {
      const details = await workflowService.getProcessInstanceDetails(
        user.tenantId,
        instanceId
      );
      setInstanceDetails(details);
      setSelectedInstance(instanceId);
      setDetailsOpen(true);
    } catch (err) {
      setError("Failed to load instance details");
    }
  };

  const handleCloseDetails = () => {
    setDetailsOpen(false);
    setSelectedInstance(null);
    setInstanceDetails(null);
  };

  const formatDuration = (millis) => {
    if (!millis) return "-";
    const seconds = Math.floor(millis / 1000);
    const minutes = Math.floor(seconds / 60);
    const hours = Math.floor(minutes / 60);

    if (hours > 0) return `${hours}h ${minutes % 60}m ${seconds % 60}s`;
    if (minutes > 0) return `${minutes}m ${seconds % 60}s`;
    return `${seconds}s`;
  };

  const getStatusChip = (status) => {
    switch (status) {
      case "RUNNING":
        return (
          <Chip
            icon={<PendingIcon />}
            label="Running"
            color="primary"
            size="small"
          />
        );
      case "COMPLETED":
        return (
          <Chip
            icon={<CheckCircleIcon />}
            label="Completed"
            color="success"
            size="small"
          />
        );
      case "FAILED":
        return (
          <Chip
            icon={<ErrorIcon />}
            label="Failed"
            color="error"
            size="small"
          />
        );
      default:
        return <Chip label={status} size="small" />;
    }
  };

  const getActivityIcon = (activityType, status) => {
    // Status takes precedence
    if (status === "ACTIVE") {
      return (
        <TimelineDot color="primary">
          <PendingIcon />
        </TimelineDot>
      );
    }

    if (status === "PENDING") {
      return (
        <TimelineDot variant="outlined" color="grey">
          <PendingIcon />
        </TimelineDot>
      );
    }

    if (status === "SKIPPED") {
      return (
        <TimelineDot variant="outlined">
          <ErrorIcon />
        </TimelineDot>
      );
    }

    // Completed activities - use activity type for icon
    switch (activityType) {
      case "START_EVENT":
      case "startEvent":
        return (
          <TimelineDot color="success">
            <PlayCircleIcon />
          </TimelineDot>
        );
      case "END_EVENT":
      case "endEvent":
        return (
          <TimelineDot color="success">
            <StopCircleIcon />
          </TimelineDot>
        );
      case "USER_TASK":
      case "userTask":
        return (
          <TimelineDot color="info">
            <CheckCircleIcon />
          </TimelineDot>
        );
      case "SERVICE_TASK":
      case "serviceTask":
        return (
          <TimelineDot color="secondary">
            <CheckCircleIcon />
          </TimelineDot>
        );
      case "EXCLUSIVE_GATEWAY":
      case "exclusiveGateway":
        return (
          <TimelineDot color="warning">
            <CheckCircleIcon />
          </TimelineDot>
        );
      default:
        return (
          <TimelineDot>
            <CheckCircleIcon />
          </TimelineDot>
        );
    }
  };

  const getActivityStatusChip = (status) => {
    switch (status) {
      case "COMPLETED":
        return <Chip label="Completed" color="success" size="small" />;
      case "ACTIVE":
        return <Chip label="Active" color="primary" size="small" />;
      case "PENDING":
        return (
          <Chip
            label="Pending"
            color="default"
            size="small"
            variant="outlined"
          />
        );
      case "SKIPPED":
        return (
          <Chip
            label="Skipped"
            color="warning"
            size="small"
            variant="outlined"
          />
        );
      default:
        return <Chip label={status} size="small" />;
    }
  };

  return (
    <SidebarLayout>
      <Box sx={{ p: 4 }}>
        <Box sx={{ display: "flex", justifyContent: "space-between", mb: 3 }}>
          <Box>
            <Typography variant="h4" component="h1" gutterBottom>
              📊 Process Monitor
            </Typography>
            <Typography variant="body2" color="textSecondary">
              Real-time monitoring for tenant: {user.tenantId}
            </Typography>
          </Box>
          <IconButton onClick={loadInstances} disabled={loading}>
            <RefreshIcon />
          </IconButton>
        </Box>

        {error && (
          <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError("")}>
            {error}
          </Alert>
        )}

        <Box sx={{ borderBottom: 1, borderColor: "divider", mb: 2 }}>
          <Tabs
            value={tabValue}
            onChange={(e, newValue) => setTabValue(newValue)}
          >
            <Tab label="All Instances" />
            <Tab label="Running" />
            <Tab label="Completed" />
          </Tabs>
        </Box>

        <TableContainer component={Paper}>
          <Table>
            <TableHead>
              <TableRow>
                <TableCell>Instance ID</TableCell>
                <TableCell>Process Key</TableCell>
                <TableCell>Business Key</TableCell>
                <TableCell>Status</TableCell>
                <TableCell align="right">Actions</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {instances.map((instance) => (
                <TableRow key={instance.processInstanceId}>
                  <TableCell>
                    <Typography variant="body2" fontFamily="monospace">
                      {instance.processInstanceId.substring(0, 8)}...
                    </Typography>
                  </TableCell>
                  <TableCell>{instance.processDefinitionKey}</TableCell>
                  <TableCell>{instance.businessKey || "-"}</TableCell>
                  <TableCell>{getStatusChip(instance.status)}</TableCell>
                  <TableCell align="right">
                    <Button
                      size="small"
                      startIcon={<VisibilityIcon />}
                      onClick={() =>
                        handleViewDetails(instance.processInstanceId)
                      }
                    >
                      View Details
                    </Button>
                  </TableCell>
                </TableRow>
              ))}
              {instances.length === 0 && !loading && (
                <TableRow>
                  <TableCell colSpan={5} align="center">
                    <Typography color="textSecondary" sx={{ py: 4 }}>
                      No process instances found
                    </Typography>
                  </TableCell>
                </TableRow>
              )}
            </TableBody>
          </Table>
        </TableContainer>

        {/* Details Dialog */}
        <Dialog
          open={detailsOpen}
          onClose={handleCloseDetails}
          maxWidth="lg"
          fullWidth
        >
          <DialogTitle>
            Process Instance Details
            {instanceDetails && (
              <Box component="span" sx={{ ml: 2 }}>
                {getStatusChip(instanceDetails.status)}
              </Box>
            )}
          </DialogTitle>
          <DialogContent>
            {instanceDetails && (
              <Grid container spacing={3}>
                {/* Overview Card */}
                <Grid item xs={12}>
                  <Card>
                    <CardContent>
                      <Typography variant="h6" gutterBottom>
                        Overview
                      </Typography>
                      <Divider sx={{ mb: 2 }} />
                      <Grid container spacing={2}>
                        <Grid item xs={12} sm={6} md={3}>
                          <Typography variant="caption" color="textSecondary">
                            Instance ID
                          </Typography>
                          <Typography variant="body2" fontFamily="monospace">
                            {instanceDetails.processInstanceId}
                          </Typography>
                        </Grid>
                        <Grid item xs={12} sm={6} md={3}>
                          <Typography variant="caption" color="textSecondary">
                            Process Key
                          </Typography>
                          <Typography variant="body2">
                            {instanceDetails.processDefinitionKey}
                          </Typography>
                        </Grid>
                        <Grid item xs={12} sm={6} md={3}>
                          <Typography variant="caption" color="textSecondary">
                            Start Time
                          </Typography>
                          <Typography variant="body2">
                            {instanceDetails.startTime
                              ? new Date(
                                  instanceDetails.startTime
                                ).toLocaleString()
                              : "-"}
                          </Typography>
                        </Grid>
                        <Grid item xs={12} sm={6} md={3}>
                          <Typography variant="caption" color="textSecondary">
                            Duration
                          </Typography>
                          <Typography variant="body2" fontWeight="bold">
                            {formatDuration(instanceDetails.durationInMillis)}
                          </Typography>
                        </Grid>
                      </Grid>
                    </CardContent>
                  </Card>
                </Grid>

                {/* Activity Timeline */}
                <Grid item xs={12} md={7}>
                  <Card>
                    <CardContent>
                      <Typography variant="h6" gutterBottom>
                        Activity Timeline
                      </Typography>
                      <Divider sx={{ mb: 2 }} />
                      <Timeline position="right">
                        {instanceDetails.activities.map((activity, index) => (
                          <TimelineItem key={index}>
                            <TimelineOppositeContent color="textSecondary">
                              {activity.startTime
                                ? new Date(
                                    activity.startTime
                                  ).toLocaleTimeString()
                                : "-"}
                              <br />
                              <Typography variant="caption">
                                {formatDuration(activity.durationInMillis)}
                              </Typography>
                            </TimelineOppositeContent>
                            <TimelineSeparator>
                              {getActivityIcon(
                                activity.activityType,
                                activity.status
                              )}
                              {index <
                                instanceDetails.activities.length - 1 && (
                                <TimelineConnector />
                              )}
                            </TimelineSeparator>
                            <TimelineContent>
                              <Typography variant="body1" fontWeight="bold">
                                {activity.activityName || activity.activityId}
                              </Typography>
                              <Typography
                                variant="caption"
                                color="textSecondary"
                                display="block"
                              >
                                {activity.activityType}
                              </Typography>
                              <Box
                                sx={{
                                  mt: 0.5,
                                  display: "flex",
                                  gap: 1,
                                  alignItems: "center",
                                  flexWrap: "wrap",
                                }}
                              >
                                {getActivityStatusChip(activity.status)}
                                {activity.injectionCount > 0 && (
                                  <Chip
                                    label={`${
                                      activity.injectionCount
                                    } injection${
                                      activity.injectionCount > 1 ? "s" : ""
                                    }`}
                                    size="small"
                                    color="secondary"
                                    variant="outlined"
                                  />
                                )}
                              </Box>
                            </TimelineContent>
                          </TimelineItem>
                        ))}
                      </Timeline>
                    </CardContent>
                  </Card>
                </Grid>

                {/* Variables */}
                <Grid item xs={12} md={5}>
                  <Card>
                    <CardContent>
                      <Typography variant="h6" gutterBottom>
                        Process Variables
                      </Typography>
                      <Divider sx={{ mb: 2 }} />
                      {Object.keys(instanceDetails.variables).length > 0 ? (
                        <Table size="small">
                          <TableBody>
                            {Object.entries(instanceDetails.variables).map(
                              ([key, value]) => (
                                <TableRow key={key}>
                                  <TableCell>
                                    <Typography
                                      variant="body2"
                                      fontWeight="bold"
                                    >
                                      {key}
                                    </Typography>
                                  </TableCell>
                                  <TableCell>
                                    <Typography
                                      variant="body2"
                                      fontFamily="monospace"
                                    >
                                      {typeof value === "object"
                                        ? JSON.stringify(value)
                                        : String(value)}
                                    </Typography>
                                  </TableCell>
                                </TableRow>
                              )
                            )}
                          </TableBody>
                        </Table>
                      ) : (
                        <Typography variant="body2" color="textSecondary">
                          No variables
                        </Typography>
                      )}
                    </CardContent>
                  </Card>
                </Grid>
              </Grid>
            )}
          </DialogContent>
          <DialogActions>
            <Button onClick={handleCloseDetails}>Close</Button>
          </DialogActions>
        </Dialog>
      </Box>
    </SidebarLayout>
  );
}
