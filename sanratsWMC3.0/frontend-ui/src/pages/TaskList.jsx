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
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
  TextField,
  Alert,
  Chip,
  IconButton,
  FormControlLabel,
  Switch,
} from "@mui/material";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import RefreshIcon from "@mui/icons-material/Refresh";
import SidebarLayout from "../components/SidebarLayout";
import { workflowService } from "../services/workflowService";
import { useAuth } from "../context/AuthContext";

export default function TaskList() {
  const { user } = useAuth();
  const [tasks, setTasks] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [openCompleteDialog, setOpenCompleteDialog] = useState(false);
  const [selectedTask, setSelectedTask] = useState(null);
  const [taskVariables, setTaskVariables] = useState({});

  useEffect(() => {
    loadTasks();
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

  const handleCompleteTask = async () => {
    try {
      // Validate approval tasks have a decision
      if (
        (selectedTask.taskDefinitionKey === "approveTask" ||
          selectedTask.taskDefinitionKey === "managerReview") &&
        taskVariables.approved === undefined
      ) {
        setError("Please select Approve or Reject before completing the task");
        return;
      }

      await workflowService.completeTask(
        user.tenantId,
        selectedTask.taskId,
        taskVariables
      );
      setOpenCompleteDialog(false);
      setSelectedTask(null);
      setTaskVariables({});
      setError("");
      loadTasks();
    } catch (err) {
      setError(err.response?.data?.message || "Failed to complete task");
    }
  };

  const openTaskDialog = (task) => {
    setSelectedTask(task);
    setTaskVariables(task.variables || {});
    setOpenCompleteDialog(true);
  };

  return (
    <SidebarLayout>
      <Box sx={{ p: 4 }}>
        <Box sx={{ display: "flex", justifyContent: "space-between", mb: 3 }}>
          <Typography variant="h4" component="h1">
            My Tasks
          </Typography>
          <IconButton onClick={loadTasks} disabled={loading}>
            <RefreshIcon />
          </IconButton>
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
                <TableCell>Task Name new</TableCell>
                <TableCell>Process Instance</TableCell>
                <TableCell>Assignee</TableCell>
                <TableCell>Created</TableCell>
                <TableCell>Variables</TableCell>
                <TableCell>Actions</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {tasks.map((task) => (
                <TableRow key={task.taskId}>
                  <TableCell>
                    <Typography variant="body1">{task.taskName}</Typography>
                    <Typography variant="caption" color="textSecondary">
                      {task.taskDefinitionKey}
                    </Typography>
                  </TableCell>
                  <TableCell>{task.processInstanceId}</TableCell>
                  <TableCell>
                    {task.assignee ? (
                      <Chip label={task.assignee} size="small" />
                    ) : (
                      <Chip
                        label="Unassigned"
                        size="small"
                        variant="outlined"
                      />
                    )}
                  </TableCell>
                  <TableCell>
                    {task.createTime
                      ? new Date(task.createTime).toLocaleString()
                      : "N/A"}
                  </TableCell>
                  <TableCell>
                    {task.variables &&
                    Object.keys(task.variables).length > 0 ? (
                      <Typography variant="caption">
                        {Object.keys(task.variables).join(", ")}
                      </Typography>
                    ) : (
                      <Typography variant="caption" color="textSecondary">
                        None
                      </Typography>
                    )}
                  </TableCell>
                  <TableCell>
                    <Button
                      size="small"
                      variant="contained"
                      startIcon={<CheckCircleIcon />}
                      onClick={() => openTaskDialog(task)}
                    >
                      Complete
                    </Button>
                  </TableCell>
                </TableRow>
              ))}
              {tasks.length === 0 && !loading && (
                <TableRow>
                  <TableCell colSpan={6} align="center">
                    <Typography color="textSecondary">
                      No active tasks. You're all caught up! 🎉
                    </Typography>
                  </TableCell>
                </TableRow>
              )}
            </TableBody>
          </Table>
        </TableContainer>

        {/* Complete Task Dialog */}
        <Dialog
          open={openCompleteDialog}
          onClose={() => setOpenCompleteDialog(false)}
          maxWidth="sm"
          fullWidth
        >
          <DialogTitle>Complete Task</DialogTitle>
          <DialogContent>
            <Typography variant="body2" color="textSecondary" sx={{ mb: 2 }}>
              Task: {selectedTask?.taskName}
            </Typography>

            {selectedTask?.variables &&
              Object.keys(selectedTask.variables).length > 0 && (
                <Box sx={{ mb: 2 }}>
                  <Typography variant="subtitle2" gutterBottom>
                    Current Variables:
                  </Typography>
                  <Paper
                    variant="outlined"
                    sx={{ p: 2, backgroundColor: "#f5f5f5" }}
                  >
                    <pre style={{ margin: 0, fontSize: "0.875rem" }}>
                      {JSON.stringify(selectedTask.variables, null, 2)}
                    </pre>
                  </Paper>
                </Box>
              )}

            {/* Simple Form for Approval Tasks */}
            {selectedTask?.taskDefinitionKey === "approveTask" ||
            selectedTask?.taskDefinitionKey === "managerReview" ? (
              <Box sx={{ mt: 2 }}>
                <Typography variant="subtitle2" gutterBottom>
                  Decision:
                </Typography>
                <Box sx={{ display: "flex", gap: 2, mb: 2 }}>
                  <Button
                    variant={
                      taskVariables.approved === true ? "contained" : "outlined"
                    }
                    color="success"
                    fullWidth
                    onClick={() =>
                      setTaskVariables({ ...taskVariables, approved: true })
                    }
                  >
                    ✓ Approve
                  </Button>
                  <Button
                    variant={
                      taskVariables.approved === false
                        ? "contained"
                        : "outlined"
                    }
                    color="error"
                    fullWidth
                    onClick={() =>
                      setTaskVariables({ ...taskVariables, approved: false })
                    }
                  >
                    ✗ Reject
                  </Button>
                </Box>
                <TextField
                  margin="dense"
                  label="Comments"
                  fullWidth
                  multiline
                  rows={3}
                  value={taskVariables.comments || ""}
                  onChange={(e) =>
                    setTaskVariables({
                      ...taskVariables,
                      comments: e.target.value,
                    })
                  }
                  placeholder="Add your review comments here..."
                  sx={{ mt: 1 }}
                />
              </Box>
            ) : (
              /* JSON editor for other tasks */
              <TextField
                margin="dense"
                label="Task Output Variables (JSON)"
                fullWidth
                multiline
                rows={6}
                value={JSON.stringify(taskVariables, null, 2)}
                onChange={(e) => {
                  try {
                    const vars = JSON.parse(e.target.value);
                    setTaskVariables(vars);
                  } catch (err) {
                    // Invalid JSON, ignore
                  }
                }}
                helperText='Example: {"approved": true, "comment": "Looks good"}'
              />
            )}
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setOpenCompleteDialog(false)}>Cancel</Button>
            <Button onClick={handleCompleteTask} variant="contained">
              Complete Task
            </Button>
          </DialogActions>
        </Dialog>
      </Box>
    </SidebarLayout>
  );
}
