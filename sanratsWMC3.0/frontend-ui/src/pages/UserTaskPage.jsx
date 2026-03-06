import { useState, useEffect } from "react";
import {
  Container,
  Typography,
  Box,
  Paper,
  Card,
  CardContent,
  CardActions,
  Button,
  TextField,
  Alert,
  CircularProgress,
  Chip,
  Grid,
  FormControl,
  InputLabel,
  Select,
  MenuItem,
  Divider,
  Switch,
  FormControlLabel,
} from "@mui/material";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import RefreshIcon from "@mui/icons-material/Refresh";
import AccessTimeIcon from "@mui/icons-material/AccessTime";
import SidebarLayout from "../components/SidebarLayout";
import { workflowService } from "../services/workflowService";
import { useAuth } from "../context/AuthContext";

export default function UserTaskPage() {
  const { user } = useAuth();
  const [tasks, setTasks] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [formData, setFormData] = useState({});

  useEffect(() => {
    loadTasks();
    // Auto-refresh every 10 seconds
    const interval = setInterval(loadTasks, 10000);
    return () => clearInterval(interval);
  }, []);

  const loadTasks = async () => {
    setLoading(true);
    try {
      const data = await workflowService.getTasks(user.tenantId);
      setTasks(data);
      setError("");
    } catch (err) {
      setError("Failed to load tasks");
    } finally {
      setLoading(false);
    }
  };

  const handleFieldChange = (taskId, fieldName, value) => {
    setFormData((prev) => ({
      ...prev,
      [taskId]: {
        ...prev[taskId],
        [fieldName]: value,
      },
    }));
  };

  const handleCompleteTask = async (task) => {
    try {
      const variables = formData[task.taskId] || {};

      // Validate approval tasks have a decision
      if (
        (task.taskDefinitionKey === "approveTask" ||
          task.taskDefinitionKey === "managerReview") &&
        variables.approved === undefined
      ) {
        setError("Please select Approve or Reject before completing the task");
        return;
      }

      await workflowService.completeTask(user.tenantId, task.taskId, variables);
      setSuccess(`Task "${task.taskName}" completed successfully!`);
      setFormData((prev) => {
        const updated = { ...prev };
        delete updated[task.taskId];
        return updated;
      });
      setTimeout(() => setSuccess(""), 5000);
      loadTasks();
    } catch (err) {
      setError(err.response?.data?.message || "Failed to complete task");
    }
  };

  const renderTaskForm = (task) => {
    const taskFormData = formData[task.taskId] || {};

    // Check if this is an approval task (approveTask or managerReview)
    if (
      task.taskDefinitionKey === "approveTask" ||
      task.taskDefinitionKey === "managerReview"
    ) {
      return (
        <Grid container spacing={2}>
          <Grid item xs={12}>
            <Typography variant="subtitle2" gutterBottom>
              Decision:
            </Typography>
            <Box sx={{ display: "flex", gap: 2, mb: 2 }}>
              <Button
                variant={
                  taskFormData.approved === true ? "contained" : "outlined"
                }
                color="success"
                fullWidth
                size="large"
                onClick={() => handleFieldChange(task.taskId, "approved", true)}
              >
                ✓ Approve
              </Button>
              <Button
                variant={
                  taskFormData.approved === false ? "contained" : "outlined"
                }
                color="error"
                fullWidth
                size="large"
                onClick={() =>
                  handleFieldChange(task.taskId, "approved", false)
                }
              >
                ✗ Reject
              </Button>
            </Box>
          </Grid>

          <Grid item xs={12}>
            <TextField
              fullWidth
              multiline
              rows={3}
              label="Comments (Optional)"
              value={taskFormData.comments || ""}
              onChange={(e) =>
                handleFieldChange(task.taskId, "comments", e.target.value)
              }
              placeholder="Add your comments or reasoning here..."
            />
          </Grid>
        </Grid>
      );
    }

    // Check if this is the simple approval process
    if (task.taskDefinitionKey === "approveRequest") {
      return (
        <Grid container spacing={2}>
          <Grid item xs={12}>
            <FormControl fullWidth>
              <InputLabel>Decision *</InputLabel>
              <Select
                value={taskFormData.decision || ""}
                onChange={(e) =>
                  handleFieldChange(task.taskId, "decision", e.target.value)
                }
                label="Decision *"
              >
                <MenuItem value="">Select...</MenuItem>
                <MenuItem value="approved">✅ Approve</MenuItem>
                <MenuItem value="rejected">❌ Reject</MenuItem>
                <MenuItem value="pending">⏳ Need More Info</MenuItem>
              </Select>
            </FormControl>
          </Grid>

          <Grid item xs={12}>
            <TextField
              fullWidth
              label="Approver Name *"
              value={taskFormData.approverName || ""}
              onChange={(e) =>
                handleFieldChange(task.taskId, "approverName", e.target.value)
              }
              placeholder="Enter your name"
            />
          </Grid>

          <Grid item xs={12}>
            <TextField
              fullWidth
              multiline
              rows={3}
              label="Comments (Optional)"
              value={taskFormData.comments || ""}
              onChange={(e) =>
                handleFieldChange(task.taskId, "comments", e.target.value)
              }
              placeholder="Add any comments or notes..."
            />
          </Grid>
        </Grid>
      );
    }

    // Generic form for other tasks
    return (
      <TextField
        fullWidth
        multiline
        rows={4}
        label="Task Output (JSON)"
        value={JSON.stringify(taskFormData, null, 2)}
        onChange={(e) => {
          try {
            const vars = JSON.parse(e.target.value);
            setFormData((prev) => ({ ...prev, [task.taskId]: vars }));
          } catch (err) {
            // Invalid JSON
          }
        }}
        helperText='Enter JSON, e.g., {"approved": true}'
      />
    );
  };

  const isFormValid = (task) => {
    const taskFormData = formData[task.taskId] || {};
    if (task.taskDefinitionKey === "approveTask") {
      // For approveTask, approved field must be set (true or false)
      return taskFormData.approved !== undefined;
    }
    if (task.taskDefinitionKey === "approveRequest") {
      return taskFormData.decision && taskFormData.approverName;
    }
    return true;
  };

  return (
    <SidebarLayout>
      <Box sx={{ p: 4 }}>
        <Box sx={{ display: "flex", justifyContent: "space-between", mb: 3 }}>
          <Box>
            <Typography variant="h4" component="h1" gutterBottom>
              📋 My Active Tasks
            </Typography>
            <Typography variant="body2" color="textSecondary">
              Complete tasks assigned to you
            </Typography>
          </Box>
          <Button
            startIcon={
              loading ? <CircularProgress size={20} /> : <RefreshIcon />
            }
            onClick={loadTasks}
            disabled={loading}
            variant="outlined"
          >
            Refresh
          </Button>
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

        {loading && tasks.length === 0 ? (
          <Box sx={{ display: "flex", justifyContent: "center", mt: 4 }}>
            <CircularProgress />
          </Box>
        ) : tasks.length === 0 ? (
          <Paper sx={{ p: 4, textAlign: "center" }}>
            <Typography variant="h6" color="textSecondary" gutterBottom>
              🎉 No pending tasks!
            </Typography>
            <Typography variant="body2" color="textSecondary">
              You're all caught up. Check back later.
            </Typography>
          </Paper>
        ) : (
          <Grid container spacing={3}>
            {tasks.map((task) => (
              <Grid item xs={12} key={task.taskId}>
                <Card elevation={3}>
                  <CardContent>
                    <Box
                      sx={{
                        display: "flex",
                        justifyContent: "space-between",
                        mb: 2,
                      }}
                    >
                      <Box>
                        <Typography variant="h6" gutterBottom>
                          {task.taskName}
                        </Typography>
                        <Chip
                          label={task.taskDefinitionKey}
                          size="small"
                          color="primary"
                          variant="outlined"
                        />
                      </Box>
                      <Chip
                        icon={<AccessTimeIcon />}
                        label={
                          task.createTime
                            ? new Date(task.createTime).toLocaleString()
                            : "N/A"
                        }
                        size="small"
                        variant="outlined"
                      />
                    </Box>

                    <Divider sx={{ my: 2 }} />

                    {/* Show process variables */}
                    {task.variables &&
                      Object.keys(task.variables).length > 0 && (
                        <Box sx={{ mb: 2 }}>
                          <Typography
                            variant="subtitle2"
                            color="textSecondary"
                            gutterBottom
                          >
                            📊 Process Information:
                          </Typography>
                          <Paper
                            variant="outlined"
                            sx={{ p: 2, backgroundColor: "#f9f9f9" }}
                          >
                            <Grid container spacing={1}>
                              {Object.entries(task.variables)
                                .filter(
                                  ([key]) =>
                                    ![
                                      "initiator",
                                      "validationStatus",
                                      "processStatus",
                                    ].includes(key)
                                )
                                .slice(0, 6)
                                .map(([key, value]) => (
                                  <Grid item xs={6} key={key}>
                                    <Typography
                                      variant="caption"
                                      color="textSecondary"
                                    >
                                      {key}:
                                    </Typography>
                                    <Typography variant="body2">
                                      {typeof value === "object"
                                        ? JSON.stringify(value)
                                        : String(value)}
                                    </Typography>
                                  </Grid>
                                ))}
                            </Grid>
                          </Paper>
                        </Box>
                      )}

                    <Divider sx={{ my: 2 }} />

                    <Typography variant="subtitle2" gutterBottom>
                      ✍️ Complete Task:
                    </Typography>
                    {renderTaskForm(task)}
                  </CardContent>

                  <CardActions sx={{ justifyContent: "flex-end", p: 2 }}>
                    <Button
                      variant="contained"
                      color="primary"
                      size="large"
                      startIcon={<CheckCircleIcon />}
                      onClick={() => handleCompleteTask(task)}
                      disabled={!isFormValid(task)}
                    >
                      Complete Task
                    </Button>
                  </CardActions>
                </Card>
              </Grid>
            ))}
          </Grid>
        )}
      </Box>
    </SidebarLayout>
  );
}
