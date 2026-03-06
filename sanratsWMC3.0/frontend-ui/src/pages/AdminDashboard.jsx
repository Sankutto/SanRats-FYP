import { useState, useEffect } from "react";
import {
  Container,
  Typography,
  Button,
  Box,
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
  Grid,
} from "@mui/material";
import AddIcon from "@mui/icons-material/Add";
import PeopleIcon from "@mui/icons-material/People";
import BusinessIcon from "@mui/icons-material/Business";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import SidebarLayout from "../components/SidebarLayout";
import MetricCard from "../components/MetricCard";
import { tenantService } from "../services/tenantService";

export default function AdminDashboard() {
  const [tenants, setTenants] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [openDialog, setOpenDialog] = useState(false);
  const [newTenant, setNewTenant] = useState({
    tenantId: "",
    name: "",
    description: "",
    adminUsername: "",
    adminPassword: "",
  });

  useEffect(() => {
    loadTenants();
  }, []);

  const loadTenants = async () => {
    setLoading(true);
    try {
      const data = await tenantService.listTenants();
      setTenants(data);
      setError("");
    } catch (err) {
      setError("Failed to load tenants");
    } finally {
      setLoading(false);
    }
  };

  const handleCreateTenant = async () => {
    try {
      await tenantService.createTenant(newTenant);
      setOpenDialog(false);
      setNewTenant({
        tenantId: "",
        name: "",
        description: "",
        adminUsername: "",
        adminPassword: "",
      });
      loadTenants();
    } catch (err) {
      setError(err.response?.data?.message || "Failed to create tenant");
    }
  };

  return (
    <SidebarLayout>
      <Box sx={{ p: 4 }}>
        {/* Header */}
        <Box sx={{ mb: 4 }}>
          <Typography
            variant="h4"
            sx={{ fontWeight: 700, color: "#1e293b", mb: 1 }}
          >
            Dashboard
          </Typography>
          <Typography variant="body2" sx={{ color: "#64748b" }}>
            Super Admin - Tenant Management
          </Typography>
        </Box>

        {error && (
          <Alert severity="error" sx={{ mb: 3 }}>
            {error}
          </Alert>
        )}

        {/* Metrics Cards */}
        <Grid container spacing={3} sx={{ mb: 4 }}>
          <Grid item xs={12} sm={6} md={4}>
            <MetricCard
              title="Total Tenants"
              value={tenants.length}
              icon={<BusinessIcon />}
              color="#3b82f6"
              loading={loading}
            />
          </Grid>
          <Grid item xs={12} sm={6} md={4}>
            <MetricCard
              title="Active Tenants"
              value={tenants.filter((t) => t.active).length}
              icon={<CheckCircleIcon />}
              color="#10b981"
              loading={loading}
            />
          </Grid>
          <Grid item xs={12} sm={6} md={4}>
            <MetricCard
              title="Total Users"
              value="0"
              icon={<PeopleIcon />}
              color="#f59e0b"
              loading={loading}
            />
          </Grid>
        </Grid>

        <Box sx={{ display: "flex", justifyContent: "space-between", mb: 3 }}>
          <Typography variant="h5" sx={{ fontWeight: 600 }}>
            Tenant Management
          </Typography>
          <Button
            variant="contained"
            startIcon={<AddIcon />}
            onClick={() => setOpenDialog(true)}
          >
            Create Tenant
          </Button>
        </Box>

        <TableContainer component={Paper}>
          <Table>
            <TableHead>
              <TableRow>
                <TableCell>Tenant ID</TableCell>
                <TableCell>Name</TableCell>
                <TableCell>Description</TableCell>
                <TableCell>Status</TableCell>
                <TableCell>Created At</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {tenants.map((tenant) => (
                <TableRow key={tenant.id}>
                  <TableCell>{tenant.tenantId}</TableCell>
                  <TableCell>{tenant.name}</TableCell>
                  <TableCell>{tenant.description}</TableCell>
                  <TableCell>
                    <Chip
                      label={tenant.active ? "Active" : "Inactive"}
                      color={tenant.active ? "success" : "default"}
                      size="small"
                    />
                  </TableCell>
                  <TableCell>
                    {new Date(tenant.createdAt).toLocaleDateString()}
                  </TableCell>
                </TableRow>
              ))}
              {tenants.length === 0 && !loading && (
                <TableRow>
                  <TableCell colSpan={5} align="center">
                    No tenants found
                  </TableCell>
                </TableRow>
              )}
            </TableBody>
          </Table>
        </TableContainer>

        <Dialog
          open={openDialog}
          onClose={() => setOpenDialog(false)}
          maxWidth="sm"
          fullWidth
        >
          <DialogTitle>Create New Tenant</DialogTitle>
          <DialogContent>
            <Typography
              variant="subtitle2"
              color="text.secondary"
              sx={{ mb: 2 }}
            >
              Tenant Information
            </Typography>
            <TextField
              autoFocus
              margin="dense"
              label="Tenant ID"
              fullWidth
              required
              value={newTenant.tenantId}
              onChange={(e) =>
                setNewTenant({ ...newTenant, tenantId: e.target.value })
              }
              helperText="Unique identifier (e.g., company-a)"
            />
            <TextField
              margin="dense"
              label="Name"
              fullWidth
              required
              value={newTenant.name}
              onChange={(e) =>
                setNewTenant({ ...newTenant, name: e.target.value })
              }
            />
            <TextField
              margin="dense"
              label="Description"
              fullWidth
              multiline
              rows={2}
              value={newTenant.description}
              onChange={(e) =>
                setNewTenant({ ...newTenant, description: e.target.value })
              }
            />

            <Typography
              variant="subtitle2"
              color="text.secondary"
              sx={{ mt: 3, mb: 1 }}
            >
              Admin User Credentials
            </Typography>
            <TextField
              margin="dense"
              label="Admin Username"
              fullWidth
              required
              value={newTenant.adminUsername}
              onChange={(e) =>
                setNewTenant({ ...newTenant, adminUsername: e.target.value })
              }
            />
            <TextField
              margin="dense"
              label="Admin Password"
              type="password"
              fullWidth
              required
              value={newTenant.adminPassword}
              onChange={(e) =>
                setNewTenant({ ...newTenant, adminPassword: e.target.value })
              }
            />
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setOpenDialog(false)}>Cancel</Button>
            <Button onClick={handleCreateTenant} variant="contained">
              Create
            </Button>
          </DialogActions>
        </Dialog>
      </Box>
    </SidebarLayout>
  );
}
