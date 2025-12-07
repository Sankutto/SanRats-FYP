/**
 * WidgetSlot Component
 *
 * The "Generic Rendering Engine" - This is the heart of declarative composition.
 *
 * CRITICAL: This component has ZERO tenant-specific knowledge.
 * It simply:
 * 1. Looks at the current page
 * 2. Looks at the slot ID it's given
 * 3. Reads the manifest to find widgets for that slot
 * 4. Dynamically loads and renders those widgets
 *
 * Research Principle: Canon of Declarative Composition
 *
 * NO if (tenant === 'A') statements allowed in this component!
 */

import React, { Suspense } from 'react';
import type { PageId, RemoteComponentProps } from '@sanrats/types';
import { useManifest, useCurrentPage } from '../../contexts/ManifestContext';
import { useDynamicRemote } from '../../hooks/useDynamicRemote';
import { useTenant } from '../../contexts/TenantContext';

interface WidgetSlotProps {
  /** Unique slot identifier (e.g., "employee-header-widget") */
  slotId: string;

  /** Optional: Override page detection */
  pageId?: PageId;

  /** Optional: Additional props to pass to all widgets in this slot */
  widgetProps?: Record<string, any>;

  /** Optional: Custom loading component */
  loadingComponent?: React.ReactNode;

  /** Optional: Custom error component */
  errorComponent?: (error: Error, retry: () => void) => React.ReactNode;

  /** Optional: Custom empty state */
  emptyComponent?: React.ReactNode;

  /** Optional: CSS class for slot container */
  className?: string;
}

/**
 * Individual Widget Renderer
 * Handles loading a single widget from manifest
 */
const WidgetRenderer: React.FC<{
  widgetConfig: any;
  remote: any;
  additionalProps?: Record<string, any>;
  errorComponent?: (error: Error, retry: () => void) => React.ReactNode;
}> = ({ widgetConfig, remote, additionalProps, errorComponent }) => {
  const { currentTenant } = useTenant();
  const { Component, loading, error, retry } = useDynamicRemote(remote, widgetConfig.module);

  if (loading) {
    return (
      <div className="flex items-center justify-center p-4">
        <div className="animate-spin w-6 h-6 border-2 border-primary-600 border-t-transparent rounded-full"></div>
      </div>
    );
  }

  if (error) {
    if (errorComponent) {
      return <>{errorComponent(error, retry)}</>;
    }

    return (
      <div className="border border-red-200 bg-red-50 rounded-lg p-4 text-sm">
        <div className="flex items-start gap-3">
          <div className="text-red-600">⚠️</div>
          <div className="flex-1">
            <p className="font-medium text-red-900">Failed to load widget</p>
            <p className="text-red-700 mt-1">{error.message}</p>
            <button
              onClick={retry}
              className="mt-2 text-red-600 hover:text-red-700 underline text-xs"
            >
              Retry
            </button>
          </div>
        </div>
      </div>
    );
  }

  if (!Component) {
    return null;
  }

  // Merge props: manifest props + additional props + standard props
  const componentProps: RemoteComponentProps = {
    tenantId: currentTenant.id,
    ...widgetConfig.props,
    ...additionalProps,
  };

  return (
    <Suspense
      fallback={
        <div className="flex items-center justify-center p-4">
          <div className="animate-spin w-6 h-6 border-2 border-primary-600 border-t-transparent rounded-full"></div>
        </div>
      }
    >
      <Component {...componentProps} />
    </Suspense>
  );
};

/**
 * WidgetSlot Component
 *
 * Generic, reusable slot component that renders widgets based on manifest.
 *
 * @example
 * // In Employees page:
 * <WidgetSlot slotId="employee-header-widget" />
 *
 * // In Payroll page:
 * <WidgetSlot slotId="payroll-calculator" />
 *
 * // In Leave page with custom props:
 * <WidgetSlot
 *   slotId="leave-approval-workflow"
 *   widgetProps={{ leaveRequestId: '123' }}
 * />
 */
export const WidgetSlot: React.FC<WidgetSlotProps> = ({
  slotId,
  pageId,
  widgetProps,
  loadingComponent,
  errorComponent,
  emptyComponent,
  className,
}) => {
  const currentPage = useCurrentPage();
  const { getWidgetsForSlot, getRemoteById, loading, error } = useManifest();

  const targetPage = pageId || currentPage;
  const widgets = getWidgetsForSlot(targetPage, slotId);

  // Show loading state while manifest loads
  if (loading) {
    if (loadingComponent) {
      return <div className={className}>{loadingComponent}</div>;
    }
    return (
      <div className={className || 'flex items-center justify-center p-6'}>
        <div className="animate-spin w-8 h-8 border-2 border-primary-600 border-t-transparent rounded-full"></div>
      </div>
    );
  }

  // Show error state if manifest failed to load
  if (error) {
    return (
      <div className={className}>
        <div className="border border-red-200 bg-red-50 rounded-lg p-4">
          <p className="text-red-900 font-medium">Failed to load manifest</p>
          <p className="text-red-700 text-sm mt-1">{error.message}</p>
        </div>
      </div>
    );
  }

  // No widgets in this slot
  if (widgets.length === 0) {
    if (emptyComponent) {
      return <div className={className}>{emptyComponent}</div>;
    }
    // Return null for empty slots (no visual indication)
    return null;
  }

  // Render all widgets in the slot
  return (
    <div className={className} data-slot-id={slotId} data-page-id={targetPage}>
      {widgets.map((widget) => {
        const remote = getRemoteById(widget.remoteId);

        if (!remote) {
          console.error(`[WidgetSlot] Remote not found for widget: ${widget.id}`);
          return (
            <div key={widget.id} className="border border-yellow-200 bg-yellow-50 rounded p-3 text-sm">
              <p className="text-yellow-900">
                ⚠️ Configuration error: Remote "{widget.remoteId}" not found
              </p>
            </div>
          );
        }

        return (
          <div key={widget.id} data-widget-id={widget.id}>
            <WidgetRenderer
              widgetConfig={widget}
              remote={remote}
              additionalProps={widgetProps}
              errorComponent={errorComponent}
            />
          </div>
        );
      })}
    </div>
  );
};

export default WidgetSlot;
