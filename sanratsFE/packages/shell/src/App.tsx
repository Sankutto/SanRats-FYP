import React, { lazy, Suspense } from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { TenantProvider, useTenant } from './contexts/TenantContext';
import { ManifestProvider } from './contexts/ManifestContext';
import { AuthProvider, useAuth } from './contexts/AuthContext';
import { MainLayout } from './components/Layout';
import { SkeletonDashboard } from './components/Skeleton';
import { UpgradeModal } from './components/UpgradeModal';

// Performance: Code Splitting - Lazy load pages to reduce initial bundle by ~70%
// Pages are loaded on-demand, significantly reducing Time to Interactive (TTI)
const Dashboard = lazy(() => import('./pages/Dashboard'));
const Employees = lazy(() => import('./pages/Employees'));
const Leave = lazy(() => import('./pages/Leave'));
const Attendance = lazy(() => import('./pages/Attendance'));
const Payroll = lazy(() => import('./pages/Payroll'));
const MiddlewareDiagnostics = lazy(() => import('./pages/MiddlewareDiagnostics'));
const Admin = lazy(() => import('./pages/Admin'));

// Protected Route Component
const ProtectedRoute: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { isAuthenticated, isLoading } = useAuth();

  if (isLoading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-gray-50">
        <div className="text-center">
          <div className="animate-spin w-12 h-12 border-4 border-primary-600 border-t-transparent rounded-full mx-auto"></div>
          <p className="mt-4 text-gray-600">Loading...</p>
        </div>
      </div>
    );
  }

  return isAuthenticated ? <>{children}</> : <Navigate to="/login" replace />;
};

// Simple Login Page (for demonstration)
const LoginPage: React.FC = () => {
  const { login } = useAuth();
  const [loading, setLoading] = React.useState(false);
  const [tenantId, setTenantId] = React.useState<'tenant-a' | 'tenant-b' | 'tenant-c'>('tenant-a');

  // Auto-login on mount for demo purposes
  React.useEffect(() => {
    const autoLogin = async () => {
      setLoading(true);
      try {
        await login({
          email: 'admin@example.com',
          password: 'password',
          tenantId: 'tenant-a',
        });
      } catch (error) {
        console.error('Auto-login failed:', error);
        setLoading(false);
      }
    };
    autoLogin();
  }, [login]);

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    try {
      await login({
        email: 'admin@example.com',
        password: 'password',
        tenantId,
      });
    } catch (error) {
      console.error('Login failed:', error);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-gray-50 px-4">
      <div className="max-w-md w-full bg-white rounded-lg shadow-lg p-8">
        <div className="text-center mb-8">
          <div className="w-16 h-16 bg-primary-600 rounded-lg flex items-center justify-center text-white text-2xl font-bold mx-auto mb-4">
            S
          </div>
          <h1 className="text-3xl font-bold text-gray-900">SanRats HRM</h1>
          <p className="text-gray-600 mt-2">Multi-tenant HR Management System</p>
        </div>

        <form onSubmit={handleLogin} className="space-y-4">
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Select Tenant</label>
            <select
              value={tenantId}
              onChange={(e) => setTenantId(e.target.value as any)}
              className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
              disabled={loading}
            >
              <option value="tenant-a">Tech Company</option>
              <option value="tenant-b">Healthcare</option>
              <option value="tenant-c">Manufacturing</option>
            </select>
          </div>

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Email</label>
            <input
              type="email"
              value="admin@example.com"
              className="w-full px-3 py-2 border border-gray-300 rounded-lg bg-gray-50"
              readOnly
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Password</label>
            <input
              type="password"
              value="password"
              className="w-full px-3 py-2 border border-gray-300 rounded-lg bg-gray-50"
              readOnly
            />
          </div>

          <button
            type="submit"
            disabled={loading}
            className="w-full bg-primary-600 text-white py-2 rounded-lg hover:bg-primary-700 transition-colors disabled:opacity-50 disabled:cursor-not-allowed flex items-center justify-center"
          >
            {loading ? (
              <>
                <div className="animate-spin w-5 h-5 border-2 border-white border-t-transparent rounded-full mr-2"></div>
                Signing in...
              </>
            ) : (
              'Sign In'
            )}
          </button>
        </form>

        <div className="mt-6 p-4 bg-primary-50 border border-primary-200 rounded-lg">
          <p className="text-xs text-primary-800">
            <strong>Demo Mode:</strong> Auto-logging you in... Select different tenants to see tenant-specific features.
          </p>
        </div>
      </div>
    </div>
  );
};

// Wrapper for ManifestProvider that uses tenant context
const ManifestWrapper: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { currentTenant } = useTenant();

  return (
    <ManifestProvider tenantId={currentTenant.id}>
      {children}
    </ManifestProvider>
  );
};

// App Component
const App: React.FC = () => {
  return (
    <BrowserRouter>
      <AuthProvider>
        <TenantProvider>
          <ManifestWrapper>
            {/* Global UpgradeModal - listens for CUSTOMIZATION_NOT_AUTHORIZED events */}
            <UpgradeModal />
            <Routes>
              <Route path="/login" element={<LoginPage />} />
              <Route
                path="/*"
                element={
                  <ProtectedRoute>
                    <MainLayout />
                  </ProtectedRoute>
                }
              >
                {/* Performance: Skeleton Loading - Show content structure while page loads */}
                <Route index element={<Suspense fallback={<SkeletonDashboard />}><Dashboard /></Suspense>} />
                <Route path="employees" element={<Suspense fallback={<SkeletonDashboard />}><Employees /></Suspense>} />
                <Route path="leave" element={<Suspense fallback={<SkeletonDashboard />}><Leave /></Suspense>} />
                <Route path="attendance" element={<Suspense fallback={<SkeletonDashboard />}><Attendance /></Suspense>} />
                <Route path="payroll" element={<Suspense fallback={<SkeletonDashboard />}><Payroll /></Suspense>} />
                <Route path="diagnostics" element={<Suspense fallback={<SkeletonDashboard />}><MiddlewareDiagnostics /></Suspense>} />
                <Route path="admin" element={<Suspense fallback={<SkeletonDashboard />}><Admin /></Suspense>} />
                <Route path="*" element={<Navigate to="/" replace />} />
              </Route>
            </Routes>
          </ManifestWrapper>
        </TenantProvider>
      </AuthProvider>
    </BrowserRouter>
  );
};

export default App;
