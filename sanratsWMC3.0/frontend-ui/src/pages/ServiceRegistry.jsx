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
} from "@mui/material";
import AddIcon from "@mui/icons-material/Add";
import EditIcon from "@mui/icons-material/Edit";
import DeleteIcon from "@mui/icons-material/Delete";
import RefreshIcon from "@mui/icons-material/Refresh";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import ErrorIcon from "@mui/icons-material/Error";
import SidebarLayout from "../components/SidebarLayout";
import { policyService } from "../services/policyService";

export default function ServiceRegistry() {
  const [services, setServices] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [openDialog, setOpenDialog] = useState(false);
  const [editingService, setEditingService] = useState(null);
  const [formData, setFormData] = useState({
    serviceKey: "",
    serviceName: "",
    endpoint: "",
    protocol: "REST",
    method: "POST",
    description: "",
    active: true,
  });

  useEffect(() => {
    loadServices();
  }, []);

  const loadServices = async () => {
    setLoading(true);
    try {
      const data = await policyService.getServices();
      setServices(data);
      setError("");
    } catch (err) {
      setError("Failed to load services");
    } finally {
      setLoading(false);
    }
  };

  const handleOpenDialog = (service = null) => {
    if (service) {
      setEditingService(service);
      setFormData({
        serviceKey: service.serviceKey,
        serviceName: service.serviceName,
        endpoint: service.endpoint,
        protocol: service.protocol,
        method: service.method || "POST",
        description: service.description || "",
        active: service.active !== false,
      });
    } else {
      setEditingService(null);
      setFormData({
        serviceKey: "",
        serviceName: "",
        endpoint: "",
        protocol: "REST",
        method: "POST",
        description: "",
        active: true,
      });
    }
    setOpenDialog(true);
  };

  const handleCloseDialog = () => {
    setOpenDialog(false);
    setEditingService(null);
    setError("");
  };

  const handleSubmit = async () => {
    try {
      if (editingService) {
        await policyService.updateService(editingService.id, formData);
        setSuccess("Service updated successfully");
      } else {
        await policyService.createService(formData);
        setSuccess("Service created successfully");
      }
      handleCloseDialog();
      loadServices();
      setTimeout(() => setSuccess(""), 3000);
    } catch (err) {
      setError(err.response?.data?.message || "Failed to save service");
    }
  };

  const handleDelete = async (id) => {
    if (!window.confirm("Are you sure you want to delete this service?")) {
      return;
    }
    try {
      await policyService.deleteService(id);
      setSuccess("Service deleted successfully");
      loadServices();
      setTimeout(() => setSuccess(""), 3000);
    } catch (err) {
      setError("Failed to delete service");
    }
  };

  return (
    <SidebarLayout>
      <Box sx={{ p: 4 }}>
        <Box sx={{ display: "flex", justifyContent: "space-between", mb: 3 }}>
          <Typography variant="h4" component="h1">
            Service Registry
          </Typography>
          <Box sx={{ display: "flex", gap: 1 }}>
            <IconButton onClick={loadServices} disabled={loading}>
              <RefreshIcon />
            </IconButton>
            <Button
              variant="contained"
              startIcon={<AddIcon />}
              onClick={() => handleOpenDialog()}
            >
              Add Service
            </Button>
          </Box>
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

        <TableContainer component={Paper}>
          <Table>
            <TableHead>
              <TableRow>
                <TableCell>Service Key</TableCell>
                <TableCell>Service Name</TableCell>
                <TableCell>Endpoint</TableCell>
                <TableCell>Protocol</TableCell>
                <TableCell>Method</TableCell>
                <TableCell>Status</TableCell>
                <TableCell>Actions</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {services.map((service) => (
                <TableRow key={service.id}>
                  <TableCell>
                    <Typography variant="body2" fontWeight="bold">
                      {service.serviceKey}
                    </Typography>
                  </TableCell>
                  <TableCell>{service.serviceName}</TableCell>
                  <TableCell>
                    <Typography
                      variant="caption"
                      sx={{
                        maxWidth: 300,
                        display: "block",
                        overflow: "hidden",
                        textOverflow: "ellipsis",
                      }}
                    >
                      {service.endpoint}
                    </Typography>
                  </TableCell>
                  <TableCell>
                    <Chip label={service.protocol} size="small" />
                  </TableCell>
                  <TableCell>{service.method || "POST"}</TableCell>
                  <TableCell>
                    {service.active ? (
                      <Chip
                        icon={<CheckCircleIcon />}
                        label="Active"
                        color="success"
                        size="small"
                      />
                    ) : (
                      <Chip
                        icon={<ErrorIcon />}
                        label="Inactive"
                        color="default"
                        size="small"
                      />
                    )}
                  </TableCell>
                  <TableCell>
                    <IconButton
                      size="small"
                      onClick={() => handleOpenDialog(service)}
                    >
                      <EditIcon />
                    </IconButton>
                    <IconButton
                      size="small"
                      onClick={() => handleDelete(service.id)}
                      color="error"
                    >
                      <DeleteIcon />
                    </IconButton>
                  </TableCell>
                </TableRow>
              ))}
              {services.length === 0 && !loading && (
                <TableRow>
                  <TableCell colSpan={7} align="center">
                    <Typography color="textSecondary">
                      No services registered. Add your first service!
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
          maxWidth="sm"
          fullWidth
        >
          <DialogTitle>
            {editingService ? "Edit Service" : "Add New Service"}
          </DialogTitle>
          <DialogContent>
            <Box
              sx={{ display: "flex", flexDirection: "column", gap: 2, mt: 1 }}
            >
              <TextField
                label="Service Key"
                fullWidth
                required
                value={formData.serviceKey}
                onChange={(e) =>
                  setFormData({ ...formData, serviceKey: e.target.value })
                }
                disabled={!!editingService}
                helperText="Unique identifier (e.g., fraud-check, risk-assessment)"
              />
              <TextField
                label="Service Name"
                fullWidth
                required
                value={formData.serviceName}
                onChange={(e) =>
                  setFormData({ ...formData, serviceName: e.target.value })
                }
              />
              <TextField
                label="Endpoint URL"
                fullWidth
                required
                value={formData.endpoint}
                onChange={(e) =>
                  setFormData({ ...formData, endpoint: e.target.value })
                }
                helperText="e.g., http://fraud-service:3003/check"
              />
              <TextField
                label="Protocol"
                select
                fullWidth
                value={formData.protocol}
                onChange={(e) =>
                  setFormData({ ...formData, protocol: e.target.value })
                }
              >
                <MenuItem value="REST">REST</MenuItem>
                <MenuItem value="RABBITMQ">RabbitMQ</MenuItem>
                <MenuItem value="GRPC">gRPC</MenuItem>
                <MenuItem value="KAFKA">Kafka</MenuItem>
              </TextField>
              {formData.protocol === "REST" && (
                <TextField
                  label="HTTP Method"
                  select
                  fullWidth
                  value={formData.method}
                  onChange={(e) =>
                    setFormData({ ...formData, method: e.target.value })
                  }
                >
                  <MenuItem value="POST">POST</MenuItem>
                  <MenuItem value="GET">GET</MenuItem>
                  <MenuItem value="PUT">PUT</MenuItem>
                  <MenuItem value="DELETE">DELETE</MenuItem>
                </TextField>
              )}
              <TextField
                label="Description"
                fullWidth
                multiline
                rows={3}
                value={formData.description}
                onChange={(e) =>
                  setFormData({ ...formData, description: e.target.value })
                }
              />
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
            </Box>
          </DialogContent>
          <DialogActions>
            <Button onClick={handleCloseDialog}>Cancel</Button>
            <Button onClick={handleSubmit} variant="contained">
              {editingService ? "Update" : "Create"}
            </Button>
          </DialogActions>
        </Dialog>
      </Box>
    </SidebarLayout>
  );
}
