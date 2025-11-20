import React, { Suspense, lazy, ComponentType } from 'react';
import type { RemoteComponentProps } from '@sanrats/types';
import { useTenant } from '../../contexts/TenantContext';
import ErrorBoundary from './ErrorBoundary';
import LoadingFallback from './LoadingFallback';

interface RemoteLoaderProps {
  moduleName: string; // e.g., "techOnboarding/OnboardingWorkflow"
  props?: Partial<RemoteComponentProps>;
  fallback?: React.ReactNode;
  onError?: (error: Error) => void;
}

/**
 * RemoteLoader Component
 *
 * Dynamically loads micro-frontend modules using Webpack Module Federation.
 * This component handles:
 * - Dynamic imports of remote modules
 * - Loading states
 * - Error boundaries
 * - Tenant context propagation
 *
 * Usage:
 * <RemoteLoader
 *   moduleName="techOnboarding/OnboardingWorkflow"
 *   props={{ employeeId: "123" }}
 *   fallback={<CustomLoadingComponent />}
 * />
 */
const RemoteLoader: React.FC<RemoteLoaderProps> = ({
  moduleName,
  props = {},
  fallback,
  onError,
}) => {
  const { currentTenant } = useTenant();

  // Parse module name
  const [scope, module] = moduleName.split('/');

  if (!scope || !module) {
    console.error('Invalid module name format. Expected "scope/module"');
    return (
      <div className="p-4 bg-error-50 border border-error-200 rounded-lg text-error-700">
        <p className="font-medium">Configuration Error</p>
        <p className="text-sm mt-1">Invalid module name: {moduleName}</p>
      </div>
    );
  }

  // Dynamically import the remote module
  const RemoteComponent = lazy(() =>
    loadRemoteModule(scope, module).catch((error) => {
      console.error(`Failed to load remote module: ${moduleName}`, error);
      if (onError) {
        onError(error);
      }
      // Return a fallback component
      return {
        default: () => (
          <div className="p-4 bg-warning-50 border border-warning-200 rounded-lg text-warning-700">
            <p className="font-medium">Module Load Failed</p>
            <p className="text-sm mt-1">
              Unable to load {moduleName}. The remote application may be offline.
            </p>
            <p className="text-xs mt-2 text-warning-600">
              Please ensure the remote application is running.
            </p>
          </div>
        ),
      };
    })
  );

  // Merge tenant context with component props
  const componentProps: RemoteComponentProps = {
    tenantId: currentTenant.id,
    ...props,
  };

  return (
    <ErrorBoundary moduleName={moduleName}>
      <Suspense fallback={fallback || <LoadingFallback moduleName={moduleName} />}>
        <RemoteComponent {...componentProps} />
      </Suspense>
    </ErrorBoundary>
  );
};

/**
 * Load remote module using Webpack Module Federation
 */
async function loadRemoteModule(scope: string, module: string): Promise<{ default: ComponentType<any> }> {
  // @ts-ignore - Webpack Module Federation runtime API
  await __webpack_init_sharing__('default');

  // @ts-ignore
  const container = window[scope];

  if (!container) {
    throw new Error(`Remote container "${scope}" not found. Is the remote application running?`);
  }

  // @ts-ignore
  await container.init(__webpack_share_scopes__.default);

  // @ts-ignore
  const factory = await container.get(`./${module}`);
  const Module = factory();

  return Module;
}

export default RemoteLoader;
