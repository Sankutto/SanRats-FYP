# Frontend UI - React + Vite + Material-UI

Multi-tenant workflow platform frontend application.

## Tech Stack

- **React 18** - UI library
- **Vite** - Build tool and dev server
- **Material-UI (MUI)** - Component library
- **React Router** - Client-side routing
- **Axios** - HTTP client
- **JWT Authentication** - Token-based auth

## Features

- 🔐 JWT-based authentication
- 👥 Role-based access control (SUPER_ADMIN, TENANT_ADMIN, TENANT_USER)
- 🏢 Tenant management (Super Admin)
- 📊 Workflow deployment (Tenant Admin)
- ✅ Task management (All Users)
- 🎨 Material Design UI
- 📱 Responsive design

## Development Setup

### Prerequisites

- Node.js 18+
- npm or yarn

### Install Dependencies

```bash
cd frontend-ui
npm install
```

### Environment Variables

Create a `.env` file:

```env
VITE_API_BASE_URL=http://localhost:8080
```

### Run Development Server

```bash
npm run dev
```

The app will be available at `http://localhost:3000`

### Build for Production

```bash
npm run build
```

## Project Structure

```
frontend-ui/
├── src/
│   ├── components/         # Reusable components
│   │   ├── Navbar.jsx
│   │   └── PrivateRoute.jsx
│   ├── context/            # React contexts
│   │   └── AuthContext.jsx
│   ├── pages/              # Page components
│   │   ├── Login.jsx
│   │   ├── AdminDashboard.jsx
│   │   ├── TenantAdminDashboard.jsx
│   │   ├── TaskList.jsx
│   │   └── Unauthorized.jsx
│   ├── services/           # API services
│   │   ├── api.js
│   │   ├── authService.js
│   │   ├── tenantService.js
│   │   └── workflowService.js
│   ├── App.jsx             # Main app component
│   └── main.jsx            # Entry point
├── index.html
├── vite.config.js
├── package.json
├── Dockerfile
└── nginx.conf
```

## User Roles & Permissions

### SUPER_ADMIN

- Create and manage tenants
- View all system data
- Full access to all features

### TENANT_ADMIN

- Deploy BPMN workflows
- Start process instances
- View tenant processes and tasks
- Manage tenant workflows

### TENANT_USER

- View assigned tasks
- Complete tasks
- View task variables
- Submit task results

## Usage

### Login

Navigate to `/login` and use demo credentials:

- **Super Admin**: `admin` / `admin123`
- **Tenant Admin**: `demo-admin` / `admin123`
- **Tenant User**: `demo-user` / `user123`

### Create Tenant (Super Admin)

1. Login as super admin
2. Click "Create Tenant"
3. Enter tenant ID, name, and description
4. Submit

### Deploy Workflow (Tenant Admin)

1. Login as tenant admin
2. Click "Deploy Workflow"
3. Enter process name
4. Paste BPMN XML content
5. Deploy

### Complete Tasks (Any User)

1. Login with any role
2. View tasks in "My Tasks"
3. Click "Complete" on a task
4. Enter task variables (JSON)
5. Submit

## Docker Deployment

### Build Image

```bash
docker build -t workflow-frontend .
```

### Run Container

```bash
docker run -p 3000:80 workflow-frontend
```

## API Integration

The frontend communicates with the backend API at `http://localhost:8080`.

### Authentication Flow

1. User submits credentials to `/auth/login`
2. Backend returns JWT token
3. Token stored in localStorage
4. All subsequent requests include token in Authorization header
5. Tenant ID included in X-Tenant-ID header

### API Endpoints Used

- `POST /auth/login` - User authentication
- `POST /tenants` - Create tenant (SUPER_ADMIN)
- `GET /tenants` - List tenants (SUPER_ADMIN)
- `POST /api/tenants/{tenantId}/deploy` - Deploy BPMN
- `GET /api/tenants/{tenantId}/processes` - List processes
- `POST /api/tenants/{tenantId}/process/start` - Start process
- `GET /api/tenants/{tenantId}/tasks` - Get tasks
- `POST /api/tenants/{tenantId}/tasks/{taskId}/complete` - Complete task

## Troubleshooting

### CORS Issues

Ensure the backend has proper CORS configuration for `http://localhost:3000`

### 401 Unauthorized

- Check if JWT token is valid
- Verify token is included in request headers
- Check token expiration

### API Connection Failed

- Verify backend is running on port 8080
- Check VITE_API_BASE_URL in .env file
- Ensure proxy configuration in vite.config.js is correct

## Contributing

1. Follow React best practices
2. Use functional components with hooks
3. Maintain consistent code style
4. Add proper error handling
5. Keep components small and focused
