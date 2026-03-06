import { AppBar, Toolbar, Typography, Button, Box } from "@mui/material";
import { useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import LogoutIcon from "@mui/icons-material/Logout";
import DashboardIcon from "@mui/icons-material/Dashboard";
import ListIcon from "@mui/icons-material/List";
import UploadIcon from "@mui/icons-material/Upload";
import TaskIcon from "@mui/icons-material/Task";
import PlayArrowIcon from "@mui/icons-material/PlayArrow";
import MonitorHeartIcon from "@mui/icons-material/MonitorHeart";
import DrawIcon from "@mui/icons-material/Draw";

export default function Navbar() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate("/login");
  };

  return (
    <AppBar position="static">
      <Toolbar>
        <Typography variant="h6" component="div" sx={{ mr: 4 }}>
          Workflow Platform
        </Typography>

        {user && (
          <>
            <Box sx={{ flexGrow: 1, display: "flex", gap: 1 }}>
              <Button
                color="inherit"
                onClick={() => navigate("/processes")}
                startIcon={<ListIcon />}
              >
                Processes
              </Button>
              <Button
                color="inherit"
                onClick={() => navigate("/deploy")}
                startIcon={<UploadIcon />}
              >
                Deploy
              </Button>
              <Button
                color="inherit"
                onClick={() => navigate("/design")}
                startIcon={<DrawIcon />}
              >
                Design
              </Button>
              <Button
                color="inherit"
                onClick={() => navigate("/start-process")}
                startIcon={<PlayArrowIcon />}
              >
                Start
              </Button>
              <Button
                color="inherit"
                onClick={() => navigate("/user-tasks")}
                startIcon={<TaskIcon />}
              >
                Tasks
              </Button>
              <Button
                color="inherit"
                onClick={() => navigate("/monitor")}
                startIcon={<MonitorHeartIcon />}
              >
                Monitor
              </Button>
              {user.role === "SUPER_ADMIN" && (
                <Button
                  color="inherit"
                  onClick={() => navigate("/admin")}
                  startIcon={<DashboardIcon />}
                >
                  Admin
                </Button>
              )}
            </Box>

            <Box sx={{ display: "flex", alignItems: "center", gap: 2 }}>
              <Typography variant="body2">
                {user.username} ({user.role})
              </Typography>
              <Typography variant="body2" color="inherit">
                Tenant: {user.tenantId}
              </Typography>
              <Button
                color="inherit"
                onClick={handleLogout}
                startIcon={<LogoutIcon />}
              >
                Logout
              </Button>
            </Box>
          </>
        )}
      </Toolbar>
    </AppBar>
  );
}
