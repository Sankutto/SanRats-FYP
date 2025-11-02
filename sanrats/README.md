# SanRats HRM - Multi-Tenant HR ERP System

> A production-quality Proof-of-Concept demonstrating a **decoupled micro-frontend architecture** for multi-tenant HR management systems.

[![Architecture](https://img.shields.io/badge/Architecture-Micro--Frontend-blue)](https://webpack.js.org/concepts/module-federation/)
[![TypeScript](https://img.shields.io/badge/TypeScript-5.9-blue)](https://www.typescriptlang.org/)
[![React](https://img.shields.io/badge/React-19.1-blue)](https://react.dev/)
[![Module Federation](https://img.shields.io/badge/Webpack-Module%20Federation-blue)](https://webpack.js.org/concepts/module-federation/)

---

## 🎯 Project Overview

This project is a **university research implementation** validating a novel architectural blueprint for multi-tenant SaaS applications. It demonstrates how micro-frontends can achieve:

- **Strong Isolation**: Each tenant's custom features are independently bundled and deployed
- **Independent Deployability**: Update tenant-specific widgets without touching the core application
- **Scalable Customization**: Architecture designed to handle hundreds of tenants with thousands of unique components

---

## 🏗️ Architecture

### System Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                         Shell Application                        │
│                         (Port 3000)                              │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐          │
│  │   Layout     │  │   Routing    │  │   Auth       │          │
│  └──────────────┘  └──────────────┘  └──────────────┘          │
│                                                                  │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │         Dynamic Remote Module Loading (Runtime)           │  │
│  └──────────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────────┘
                              ↓ (Module Federation)
    ┌─────────────┬─────────────┬─────────────┬─────────────┬─────────────┐
    │   Remote 1  │   Remote 2  │   Remote 3  │   Remote 4  │   Remote 5  │
    │  Tech       │  Healthcare │   Tech      │Manufacturing│   Tech      │
    │  Onboarding │   License   │ Commission  │   Leave     │  Project    │
    │  (3001)     │   (3002)    │   (3003)    │   (3004)    │ Approval    │
    └─────────────┴─────────────┴─────────────┴─────────────┴─────────────┘
```

### Technology Stack

| Layer | Technology | Purpose |
|-------|-----------|---------|
| **Build System** | Webpack 5 + Module Federation | Runtime module loading & sharing |
| **Frontend** | React 19 + TypeScript | UI components & type safety |
| **Styling** | Tailwind CSS | Utility-first styling |
| **State Management** | Zustand + React Context | Global state & tenant context |
| **Monorepo** | pnpm Workspaces | Dependency management |
| **Routing** | React Router v6 | Client-side navigation |
| **Testing** | Vitest + Testing Library | Unit & integration tests |

---

## 📁 Project Structure

```
sanrats/
├── packages/
│   ├── shell/                                    # Main Container App (Port 3000)
│   │   ├── src/
│   │   │   ├── components/
│   │   │   │   ├── Layout/                       # Header, Sidebar, Layout
│   │   │   │   ├── UI/                          # Reusable UI components
│   │   │   │   └── RemoteLoader/                # Dynamic module loader
│   │   │   ├── contexts/                        # React contexts (Auth, Tenant)
│   │   │   ├── pages/                           # Main application pages
│   │   │   │   ├── Dashboard.tsx
│   │   │   │   ├── Employees.tsx                # Scenario 1: Component Swap
│   │   │   │   ├── Leave.tsx                    # Scenario 3: Multi-Step Workflow
│   │   │   │   ├── Attendance.tsx
│   │   │   │   └── Payroll.tsx                  # Scenario 2: Feature Existence
│   │   │   ├── services/                        # API layer with mock data
│   │   │   └── App.tsx                          # Root component
│   │   └── webpack.config.js                    # Module Federation config
│   │
│   ├── remote-tech-onboarding/                  # Tenant A Widget (Port 3001)
│   │   └── src/OnboardingWorkflow.tsx
│   │
│   ├── remote-healthcare-license/               # Tenant B Widget (Port 3002)
│   │   └── src/LicenseVerification.tsx
│   │
│   ├── remote-tech-commission/                  # Tenant A Widget (Port 3003)
│   │   └── src/CommissionCalculation.tsx
│   │
│   ├── remote-manufacturing-leave/              # Tenant C Widget (Port 3004)
│   │   └── src/LeaveEligibility.tsx
│   │
│   └── remote-tech-project-approval/            # Tenant A Widget (Port 3005)
│       └── src/ProjectBasedApproval.tsx
│
├── shared/
│   ├── types/                                    # Shared TypeScript types
│   └── utils/                                    # Shared utility functions
│
├── pnpm-workspace.yaml                           # Workspace configuration
└── package.json                                  # Root package scripts
```

---

## 🎭 Three Demonstration Scenarios

### Scenario 1: Component Swap (Employees Page)

**What it demonstrates**: Different tenants see completely different widgets in the same UI location.

- **Tenant A (Tech)**: Sees `OnboardingWorkflow` widget with equipment provisioning checklist
- **Tenant B (Healthcare)**: Sees `LicenseVerification` widget for medical license checks
- **Tenant C (Manufacturing)**: Sees standard employee list only (no widget)

**How it works**:
```tsx
{hasFeature('onboarding') && currentTenant.id === 'tenant-a' ? (
  <RemoteLoader moduleName="techOnboarding/OnboardingWorkflow" />
) : hasFeature('license-verification') && currentTenant.id === 'tenant-b' ? (
  <RemoteLoader moduleName="healthcareLicense/LicenseVerification" />
) : (
  <div>No tenant-specific widgets</div>
)}
```

---

### Scenario 2: Feature Existence (Payroll Page)

**What it demonstrates**: Features that only exist for specific tenants (not just hidden, but absent from the DOM).

- **Tenant A (Tech)**: Commission calculator widget is loaded and visible
- **Tenant B & C**: Feature doesn't exist at all in the DOM

**How it works**:
```tsx
{hasFeature('commission') && currentTenant.id === 'tenant-a' && (
  <RemoteLoader moduleName="techCommission/CommissionCalculation" />
)}
```

---

### Scenario 3: Multi-Step Workflow (Leave Page)

**What it demonstrates**: Dynamic workflow changes based on tenant requirements.

- **Tenant A (Tech)**: After leave request → Must complete project approval (2 steps)
- **Tenant C (Manufacturing)**: Leave eligibility check → Direct submission (1 step)

**How it works**:
```tsx
const handleLeaveRequest = async (data) => {
  const newLeave = await leaveService.create(data);

  if (currentTenant.id === 'tenant-a' && hasFeature('project-approval')) {
    setPendingLeaveData(newLeave);
    setWorkflowStep(2); // Trigger step 2: Load ProjectBasedApproval widget
  } else {
    // Single-step workflow complete
  }
};
```

---

## 🚀 Getting Started

### Prerequisites

- Node.js >= 18.0.0
- pnpm >= 8.0.0

### Installation

```bash
# Install pnpm globally (if not already installed)
npm install -g pnpm

# Navigate to the sanrats directory
cd sanrats

# Install all dependencies
pnpm install
```

### Development

```bash
# Start all applications concurrently (Shell + 5 Remotes)
pnpm dev

# Or start individually:
pnpm dev:shell                    # Port 3000
pnpm dev:tech-onboarding          # Port 3001
pnpm dev:healthcare-license       # Port 3002
pnpm dev:tech-commission          # Port 3003
pnpm dev:manufacturing-leave      # Port 3004
pnpm dev:tech-project-approval    # Port 3005
```

Open http://localhost:3000 in your browser.

### Build for Production

```bash
# Build all packages
pnpm build
```

### Testing

```bash
# Run all tests
pnpm test

# Run integration tests
pnpm test:integration
```

---

## 🔑 Key Features

### 1. Mock API with Easy Backend Integration

The system uses mock data by default but is designed for seamless backend integration:

**Toggle Mock Mode**: `packages/shell/src/services/config.ts`

```typescript
export const USE_MOCK_API = true; // Change to false for real API
```

All API services automatically switch between mock and real endpoints. When you're ready to integrate with the backend:

1. Set `USE_MOCK_API = false`
2. Ensure your Spring Boot backend is running on `localhost:8080`
3. Ensure your API Gateway is running on `localhost:8080/api/v1/proxy`

### 2. JWT Authentication

Mock authentication is implemented with the same flow as production:

- Login → Receive JWT tokens (access + refresh)
- Tokens stored in localStorage
- Automatic token refresh on 401
- X-Tenant-ID header injection

### 3. Middleware Integration

All API calls are configured to work with your existing Go gateway:

```typescript
// Automatically adds:
headers: {
  'Authorization': `Bearer ${accessToken}`,
  'X-Tenant-ID': currentTenantId,
  'Content-Type': 'application/json'
}
```

---

## 🎨 UI/UX Design

Design inspired by: Rippling, Gusto, Workday

**Color System**:
- Tenant A (Tech): Blue (#3b82f6)
- Tenant B (Healthcare): Green (#10b981)
- Tenant C (Manufacturing): Orange (#f59e0b)

**Components**: Modern, clean interface with:
- Card-based layouts
- Contextual badges
- Responsive tables
- Modal dialogs
- Loading states
- Error boundaries

---

## 🔧 Configuration

### Module Federation

Each remote is configured in `packages/shell/webpack.config.js`:

```javascript
remotes: {
  techOnboarding: 'techOnboarding@http://localhost:3001/remoteEntry.js',
  healthcareLicense: 'healthcareLicense@http://localhost:3002/remoteEntry.js',
  techCommission: 'techCommission@http://localhost:3003/remoteEntry.js',
  manufacturingLeave: 'manufacturingLeave@http://localhost:3004/remoteEntry.js',
  techProjectApproval: 'techProjectApproval@http://localhost:3005/remoteEntry.js',
}
```

### Tenant Configuration

Tenants are defined in `packages/shell/src/contexts/TenantContext.tsx`:

```typescript
const TENANTS: Tenant[] = [
  {
    id: 'tenant-a',
    name: 'Tech Company',
    industry: 'Technology',
    features: ['onboarding', 'commission', 'project-approval'],
  },
  // ...
];
```

---

## 🐛 Troubleshooting

### Remote Module Not Loading

**Error**: `Remote container "techOnboarding" not found`

**Solution**: Ensure the remote application is running on the correct port

```bash
# Check if remote is running
curl http://localhost:3001/remoteEntry.js
```

### CORS Issues

**Solution**: All webpack dev servers are configured with CORS headers. If you still encounter issues, ensure your browser allows cross-origin requests.

### Port Already in Use

**Solution**: Change the port in the remote's `webpack.config.js`:

```javascript
devServer: {
  port: 3001, // Change this
}
```

---

## 📝 Adding a New Tenant

1. **Update Tenant Config**: Add new tenant in `contexts/TenantContext.tsx`
2. **Create Remote Widget**: Generate new remote package if needed
3. **Update Module Federation**: Add remote to shell's webpack config
4. **Update Feature Flags**: Add tenant-specific features

Example:
```typescript
{
  id: 'tenant-d',
  name: 'Retail Company',
  industry: 'Retail',
  features: ['inventory-management', 'pos-integration'],
}
```

---

## 🔒 Security Considerations

- JWT token expiration handling
- Automatic token refresh
- Secure storage in localStorage (consider HttpOnly cookies for production)
- X-Tenant-ID validation on backend
- CORS properly configured

---

## 📚 Research Context

This implementation serves as the practical validation for an architectural research paper on multi-tenant SaaS applications. Key contributions:

1. **Runtime Composition**: Unlike build-time composition, modules are loaded dynamically
2. **True Isolation**: Each tenant's code is completely separate
3. **Independent Scaling**: Deploy and scale tenant-specific features independently
4. **Failure Isolation**: Error boundaries prevent tenant-specific failures from crashing the app

---

## 📄 License

This project is part of academic research.

---

## 🙏 Acknowledgments

- **Middleware Team**: For the Go API Gateway integration
- **Backend Team**: For the Spring Boot microservices architecture
- **Webpack Team**: For Module Federation technology

---

**Built for research in micro-frontend architectures**
