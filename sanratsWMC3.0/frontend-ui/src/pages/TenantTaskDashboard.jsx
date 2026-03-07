import React, { useState, useEffect } from "react";
import {
  Container,
  Typography,
  Paper,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Button,
  Box,
  Chip,
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
  TextField,
  CircularProgress,
  Alert,
  Card,
  CardContent,
  Grid,
} from "@mui/material";
import SidebarLayout from "../components/SidebarLayout";
import axios from "axios";

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || "http://localhost:8080";

function TenantTaskDashboard() {
  const [tasks, setTasks] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [selectedTask, setSelectedTask] = useState(null);
  const [taskData, setTaskData] = useState({});
  const [completingTask, setCompletingTask] = useState(false);

  // Get tenant info from localStorage (would come from login in production)
  const tenantId = localStorage.getItem("tenantId") || "demo-tenant";
  const token = localStorage.getItem("token");

  useEffect(() => {
    fetchTasks();
    const interval = setInterval(fetchTasks, 10000); // Refresh every 10 seconds
    return () => clearInterval(interval);
  }, []);

  const fetchTasks = async () => {
    setLoading(true);
    setError("");
    try {
      const response = await axios.get(
        `${API_BASE_URL}/api/tenants/${tenantId}/tasks`,
        {
          headers: { Authorization: `Bearer ${token}` },
        }
      );
      setTasks(response.data || []);
    } catch (err) {
      console.error("Error fetching tasks:", err);
      setError(err.response?.data?.message || "Failed to fetch tasks");
    } finally {
      setLoading(false);
    }
  };

  const handleOpenTaskDialog = (task) => {
    setSelectedTask(task);
    // Pre-populate with existing variables
    setTaskData(task.variables || {});
  };

  const handleCloseTaskDialog = () => {
    setSelectedTask(null);
    setTaskData({});
  };

  const handleCompleteTask = async () => {
    if (!selectedTask) return;

    setCompletingTask(true);
    setError("");

    try {
      await axios.post(
        `${API_BASE_URL}/api/tenants/${tenantId}/tasks/${selectedTask.id}/complete`,
        { variables: taskData },
        {
          headers: { Authorization: `Bearer ${token}` },
        }
      );

      // Refresh task list
      await fetchTasks();
      handleCloseTaskDialog();
    } catch (err) {
      console.error("Error completing task:", err);
      setError(err.response?.data?.message || "Failed to complete task");
    } finally {
      setCompletingTask(false);
    }
  };

  const getTaskPriority = (taskName) => {
    if (taskName?.includes("fraud") || taskName?.includes("manual-review")) {
      return "high";
    }
    if (taskName?.includes("provision") || taskName?.includes("approval")) {
      return "medium";
    }
    return "low";
  };

  const getPriorityColor = (priority) => {
    switch (priority) {
      case "high":
        return "error";
      case "medium":
        return "warning";
      default:
        return "success";
    }
  };

  const renderTaskFields = () => {
    if (!selectedTask) return null;

    const taskName = selectedTask.name || selectedTask.taskDefinitionKey;

    // Define fields based on task type
    const fieldConfigs = {
      "provision-resources": [
        {
          key: "resourcesProvisioned",
          label: "Resources Provisioned?",
          type: "select",
          options: ["Yes", "No"],
        },
        {
          key: "resourceDetails",
          label: "Resource Details",
          type: "text",
          multiline: true,
        },
      ],
      "manual-fraud-review": [
        {
          key: "fraudApproved",
          label: "Approve Transaction?",
          type: "select",
          options: ["Approve", "Reject"],
        },
        {
          key: "reviewNotes",
          label: "Review Notes",
          type: "text",
          multiline: true,
        },
      ],
      "approve-subscription": [
        {
          key: "approved",
          label: "Approve Subscription?",
          type: "select",
          options: ["Yes", "No"],
        },
        { key: "approvalNotes", label: "Notes", type: "text", multiline: true },
      ],
    };

    const fields = fieldConfigs[taskName] || [
      {
        key: "completed",
        label: "Task Completed?",
        type: "select",
        options: ["Yes", "No"],
      },
      { key: "notes", label: "Notes", type: "text", multiline: true },
    ];

    return fields.map((field) => (
      <Box key={field.key} sx={{ mb: 2 }}>
        {field.type === "select" ? (
          <TextField
            select
            fullWidth
            label={field.label}
            value={taskData[field.key] || ""}
            onChange={(e) =>
              setTaskData({ ...taskData, [field.key]: e.target.value })
            }
            SelectProps={{ native: true }}
          >
            <option value="">-- Select --</option>
            {field.options.map((option) => (
              <option key={option} value={option}>
                {option}
              </option>
            ))}
          </TextField>
        ) : (
          <TextField
            fullWidth
            label={field.label}
            multiline={field.multiline}
            rows={field.multiline ? 4 : 1}
            value={taskData[field.key] || ""}
            onChange={(e) =>
              setTaskData({ ...taskData, [field.key]: e.target.value })
            }
          />
        )}
      </Box>
    ));
  };

  return (
    <SidebarLayout>
      <Box sx={{ p: 4 }}>
        <Typography variant="h4" gutterBottom>
          My Tasks Dashboard
        </Typography>
        <Typography variant="body1" color="text.secondary" gutterBottom>
          Tenant: {tenantId}
        </Typography>

        {/* Summary Cards */}
        <Grid container spacing={3} sx={{ mb: 3 }}>
          <Grid item xs={12} sm={4}>
            <Card>
              <CardContent>
                <Typography color="text.secondary" gutterBottom>
                  Total Tasks
                </Typography>
                <Typography variant="h3">{tasks.length}</Typography>
              </CardContent>
            </Card>
          </Grid>
          <Grid item xs={12} sm={4}>
            <Card>
              <CardContent>
                <Typography color="text.secondary" gutterBottom>
                  High Priority
                </Typography>
                <Typography variant="h3" color="error">
                  {
                    tasks.filter((t) => getTaskPriority(t.name) === "high")
                      .length
                  }
                </Typography>
              </CardContent>
            </Card>
          </Grid>
          <Grid item xs={12} sm={4}>
            <Card>
              <CardContent>
                <Typography color="text.secondary" gutterBottom>
                  Medium Priority
                </Typography>
                <Typography variant="h3" color="warning.main">
                  {
                    tasks.filter((t) => getTaskPriority(t.name) === "medium")
                      .length
                  }
                </Typography>
              </CardContent>
            </Card>
          </Grid>
        </Grid>

        {error && (
          <Alert severity="error" sx={{ mb: 2 }}>
            {error}
          </Alert>
        )}

        {/* Tasks Table */}
        <Paper>
          <TableContainer>
            <Table>
              <TableHead>
                <TableRow>
                  <TableCell>Task Name</TableCell>
                  <TableCell>Process Instance</TableCell>
                  <TableCell>Priority</TableCell>
                  <TableCell>Created</TableCell>
                  <TableCell>Actions</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {loading && tasks.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={5} align="center">
                      <CircularProgress />
                    </TableCell>
                  </TableRow>
                ) : tasks.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={5} align="center">
                      <Typography color="text.secondary">
                        No pending tasks
                      </Typography>
                    </TableCell>
                  </TableRow>
                ) : (
                  tasks.map((task) => {
                    const priority = getTaskPriority(task.name);
                    return (
                      <TableRow key={task.id}>
                        <TableCell>
                          <Typography variant="body2" fontWeight="bold">
                            {task.name || task.taskDefinitionKey}
                          </Typography>
                          {task.description && (
                            <Typography
                              variant="caption"
                              color="text.secondary"
                            >
                              {task.description}
                            </Typography>
                          )}
                        </TableCell>
                        <TableCell>
                          <Typography
                            variant="caption"
                            sx={{ fontFamily: "monospace" }}
                          >
                            {task.processInstanceId?.substring(0, 20)}...
                          </Typography>
                        </TableCell>
                        <TableCell>
                          <Chip
                            label={priority.toUpperCase()}
                            color={getPriorityColor(priority)}
                            size="small"
                          />
                        </TableCell>
                        <TableCell>
                          {task.createTime
                            ? new Date(task.createTime).toLocaleString()
                            : "N/A"}
                        </TableCell>
                        <TableCell>
                          <Button
                            variant="contained"
                            size="small"
                            onClick={() => handleOpenTaskDialog(task)}
                          >
                            Complete
                          </Button>
                        </TableCell>
                      </TableRow>
                    );
                  })
                )}
              </TableBody>
            </Table>
          </TableContainer>
        </Paper>

        {/* Task Completion Dialog */}
        <Dialog
          open={Boolean(selectedTask)}
          onClose={handleCloseTaskDialog}
          maxWidth="sm"
          fullWidth
        >
          <DialogTitle>
            Complete Task:{" "}
            {selectedTask?.name || selectedTask?.taskDefinitionKey}
          </DialogTitle>
          <DialogContent>
            {selectedTask?.description && (
              <Alert severity="info" sx={{ mb: 2 }}>
                {selectedTask.description}
              </Alert>
            )}

            {/* Show existing variables */}
            {selectedTask?.variables &&
              Object.keys(selectedTask.variables).length > 0 && (
                <Box sx={{ mb: 3 }}>
                  <Typography variant="subtitle2" gutterBottom>
                    Process Variables:
                  </Typography>
                  <Paper variant="outlined" sx={{ p: 2, bgcolor: "grey.50" }}>
                    <pre
                      style={{ margin: 0, fontSize: "12px", overflow: "auto" }}
                    >
                      {JSON.stringify(selectedTask.variables, null, 2)}
                    </pre>
                  </Paper>
                </Box>
              )}

            {renderTaskFields()}

            {error && (
              <Alert severity="error" sx={{ mt: 2 }}>
                {error}
              </Alert>
            )}
          </DialogContent>
          <DialogActions>
            <Button onClick={handleCloseTaskDialog} disabled={completingTask}>
              Cancel
            </Button>
            <Button
              variant="contained"
              onClick={handleCompleteTask}
              disabled={completingTask}
            >
              {completingTask ? (
                <CircularProgress size={24} />
              ) : (
                "Complete Task"
              )}
            </Button>
          </DialogActions>
        </Dialog>
      </Box>
    </SidebarLayout>
  );
}

export default TenantTaskDashboard;
