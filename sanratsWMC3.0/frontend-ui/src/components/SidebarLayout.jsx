import { useState } from "react";
import {
  Box,
  Drawer,
  List,
  ListItem,
  ListItemButton,
  ListItemIcon,
  ListItemText,
  Typography,
  Avatar,
  Divider,
  IconButton,
  Menu,
  MenuItem,
} from "@mui/material";
import { useNavigate, useLocation } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import DashboardIcon from "@mui/icons-material/Dashboard";
import ListIcon from "@mui/icons-material/List";
import PlayArrowIcon from "@mui/icons-material/PlayArrow";
import TaskIcon from "@mui/icons-material/Task";
import UploadIcon from "@mui/icons-material/Upload";
import MonitorHeartIcon from "@mui/icons-material/MonitorHeart";
import DrawIcon from "@mui/icons-material/Draw";
import PeopleIcon from "@mui/icons-material/People";
import PolicyIcon from "@mui/icons-material/Policy";
import StorageIcon from "@mui/icons-material/Storage";
import SettingsIcon from "@mui/icons-material/Settings";
import LogoutIcon from "@mui/icons-material/Logout";
import ExpandMoreIcon from "@mui/icons-material/ExpandMore";

const DRAWER_WIDTH = 240;

export default function SidebarLayout({ children }) {
  const navigate = useNavigate();
  const location = useLocation();
  const { user, logout } = useAuth();
  const [anchorEl, setAnchorEl] = useState(null);

  const handleLogout = () => {
    logout();
    navigate("/login");
  };

  const handleProfileClick = (event) => {
    setAnchorEl(event.currentTarget);
  };

  const handleProfileClose = () => {
    setAnchorEl(null);
  };

  // Define menu items based on user role
  const getMenuItems = () => {
    const commonItems = [
      {
        text: "Dashboard",
        icon: <DashboardIcon />,
        path: user?.role === "SUPER_ADMIN" ? "/admin" : "/tenant-admin",
      },
      { text: "Processes", icon: <ListIcon />, path: "/processes" },
      { text: "My Tasks", icon: <TaskIcon />, path: "/my-tasks" },
      { text: "Deploy BPMN", icon: <UploadIcon />, path: "/deploy" },
      { text: "Monitor", icon: <MonitorHeartIcon />, path: "/monitor" },
    ];

    if (user?.role === "SUPER_ADMIN") {
      commonItems.push({
        text: "Policies",
        icon: <PolicyIcon />,
        path: "/policies",
      });
      commonItems.push({
        text: "Services",
        icon: <StorageIcon />,
        path: "/services",
      });
    }

    commonItems.push({ text: "Designer", icon: <DrawIcon />, path: "/design" });

    return commonItems;
  };

  const menuItems = getMenuItems();

  return (
    <Box sx={{ display: "flex", minHeight: "100vh" }}>
      {/* Sidebar */}
      <Drawer
        variant="permanent"
        sx={{
          width: DRAWER_WIDTH,
          flexShrink: 0,
          "& .MuiDrawer-paper": {
            width: DRAWER_WIDTH,
            boxSizing: "border-box",
            backgroundColor: "#1a1d2e",
            color: "#ffffff",
            borderRight: "none",
          },
        }}
      >
        {/* Logo Section */}
        <Box sx={{ p: 3, display: "flex", alignItems: "center", gap: 2 }}>
          <Avatar
            sx={{
              bgcolor: "#3b82f6",
              width: 40,
              height: 40,
              fontSize: "1.2rem",
              fontWeight: "bold",
            }}
          >
            W
          </Avatar>
          <Box>
            <Typography
              variant="h6"
              sx={{ fontWeight: 600, fontSize: "1.1rem" }}
            >
              Workflow HRM
            </Typography>
            <Typography
              variant="caption"
              sx={{ color: "#94a3b8", fontSize: "0.75rem" }}
            >
              {user?.tenantId || "System"}
            </Typography>
          </Box>
        </Box>

        <Divider sx={{ borderColor: "rgba(255, 255, 255, 0.1)", mx: 2 }} />

        {/* Navigation Menu */}
        <List sx={{ px: 2, pt: 2 }}>
          {menuItems.map((item) => {
            const isActive = location.pathname === item.path;
            return (
              <ListItem key={item.text} disablePadding sx={{ mb: 0.5 }}>
                <ListItemButton
                  onClick={() => navigate(item.path)}
                  sx={{
                    borderRadius: 2,
                    backgroundColor: isActive ? "#3b82f6" : "transparent",
                    color: isActive ? "#ffffff" : "#94a3b8",
                    "&:hover": {
                      backgroundColor: isActive
                        ? "#3b82f6"
                        : "rgba(59, 130, 246, 0.1)",
                      color: "#ffffff",
                    },
                    transition: "all 0.2s",
                    py: 1.5,
                  }}
                >
                  <ListItemIcon
                    sx={{
                      color: "inherit",
                      minWidth: 40,
                    }}
                  >
                    {item.icon}
                  </ListItemIcon>
                  <ListItemText
                    primary={item.text}
                    primaryTypographyProps={{
                      fontSize: "0.9rem",
                      fontWeight: isActive ? 600 : 400,
                    }}
                  />
                </ListItemButton>
              </ListItem>
            );
          })}
        </List>

        {/* Footer Section */}
        <Box sx={{ mt: "auto", p: 2 }}>
          <Divider sx={{ borderColor: "rgba(255, 255, 255, 0.1)", mb: 2 }} />

          <Box
            sx={{
              display: "flex",
              alignItems: "center",
              justifyContent: "space-between",
              p: 1.5,
              borderRadius: 2,
              backgroundColor: "rgba(255, 255, 255, 0.05)",
              cursor: "pointer",
              "&:hover": {
                backgroundColor: "rgba(255, 255, 255, 0.08)",
              },
            }}
            onClick={handleProfileClick}
          >
            <Box sx={{ display: "flex", alignItems: "center", gap: 1.5 }}>
              <Avatar
                sx={{
                  bgcolor: "#10b981",
                  width: 36,
                  height: 36,
                  fontSize: "0.9rem",
                }}
              >
                {user?.username?.charAt(0).toUpperCase()}
              </Avatar>
              <Box>
                <Typography
                  variant="body2"
                  sx={{ fontWeight: 600, fontSize: "0.85rem" }}
                >
                  {user?.username}
                </Typography>
                <Typography
                  variant="caption"
                  sx={{ color: "#94a3b8", fontSize: "0.7rem" }}
                >
                  {user?.role}
                </Typography>
              </Box>
            </Box>
            <ExpandMoreIcon sx={{ fontSize: 20, color: "#94a3b8" }} />
          </Box>

          <Menu
            anchorEl={anchorEl}
            open={Boolean(anchorEl)}
            onClose={handleProfileClose}
            PaperProps={{
              sx: {
                mt: 1,
                minWidth: 200,
              },
            }}
          >
            <MenuItem onClick={handleLogout}>
              <LogoutIcon sx={{ mr: 1.5, fontSize: 20 }} />
              Logout
            </MenuItem>
          </Menu>

          <Typography
            variant="caption"
            sx={{
              display: "block",
              textAlign: "center",
              color: "#64748b",
              mt: 2,
              fontSize: "0.7rem",
            }}
          >
            Workflow Engine v1.0.0
            <br />
            Policy-Driven Architecture
          </Typography>
        </Box>
      </Drawer>

      {/* Main Content */}
      <Box
        component="main"
        sx={{
          flexGrow: 1,
          backgroundColor: "#f1f5f9",
          minHeight: "100vh",
          overflow: "auto",
        }}
      >
        {children}
      </Box>
    </Box>
  );
}
