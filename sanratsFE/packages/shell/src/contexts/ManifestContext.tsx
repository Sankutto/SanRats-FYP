/**
 * Manifest Context
 *
 * Provides tenant manifest to the entire application.
 * Automatically loads manifest when tenant changes.
 * Preloads remote modules for performance.
 *
 * Research Principle: Central orchestrator for declarative composition
 */

import React, { createContext, useContext, useEffect, useState, useCallback } from 'react';
import type { TenantManifest, TenantId, RemoteModule, WidgetConfig, PageId } from '@sanrats/types';
import { manifestService } from '../services/manifestService';
import { preloadRemote } from '../hooks/useDynamicRemote';

interface ManifestContextValue {
  manifest: TenantManifest | null;
  loading: boolean;
  error: Error | null;

  // Helper methods
  getRemoteById: (remoteId: string) => RemoteModule | undefined;
  getWidgetsForSlot: (pageId: PageId, slotId: string) => WidgetConfig[];
  hasWidgetsInSlot: (pageId: PageId, slotId: string) => boolean;

  // Manual refresh
  refreshManifest: () => Promise<void>;
}

const ManifestContext = createContext<ManifestContextValue | undefined>(undefined);

interface ManifestProviderProps {
  children: React.ReactNode;
  tenantId: TenantId;
}

/**
 * Manifest Provider
 *
 * Fetches and provides tenant manifest based on current tenant.
 * Automatically preloads remote modules for better performance.
 */
export const ManifestProvider: React.FC<ManifestProviderProps> = ({ children, tenantId }) => {
  const [manifest, setManifest] = useState<TenantManifest | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<Error | null>(null);

  const loadManifest = useCallback(async () => {
    if (!tenantId) {
      setLoading(false);
      return;
    }

    console.log(`[Manifest Context] Loading manifest for tenant: ${tenantId}`);
    setLoading(true);
    setError(null);

    try {
      // Fetch manifest from service
      const newManifest = await manifestService.getManifest(tenantId);
      setManifest(newManifest);

      // Preload all remotes for better performance
      console.log(`[Manifest Context] Preloading ${newManifest.remotes.length} remotes...`);
      await Promise.allSettled(
        newManifest.remotes.map((remote) => preloadRemote(remote))
      );
      console.log(`[Manifest Context] Remotes preloaded for tenant: ${tenantId}`);

      setLoading(false);
    } catch (err) {
      console.error('[Manifest Context] Failed to load manifest:', err);
      setError(err instanceof Error ? err : new Error(String(err)));
      setLoading(false);
    }
  }, [tenantId]);

  // Load manifest when tenant changes
  useEffect(() => {
    loadManifest();
  }, [loadManifest]);

  // Helper: Get remote by ID
  const getRemoteById = useCallback(
    (remoteId: string): RemoteModule | undefined => {
      return manifest?.remotes.find((r) => r.id === remoteId);
    },
    [manifest]
  );

  // Helper: Get widgets for a specific slot on a specific page
  const getWidgetsForSlot = useCallback(
    (pageId: PageId, slotId: string): WidgetConfig[] => {
      if (!manifest) return [];

      const pageSlots = manifest.layout.pages[pageId]?.slots;
      if (!pageSlots) return [];

      const widgets = pageSlots[slotId] || [];

      // Sort by order (lower = first)
      return widgets.sort((a, b) => (a.order || 0) - (b.order || 0));
    },
    [manifest]
  );

  // Helper: Check if a slot has any widgets
  const hasWidgetsInSlot = useCallback(
    (pageId: PageId, slotId: string): boolean => {
      return getWidgetsForSlot(pageId, slotId).length > 0;
    },
    [getWidgetsForSlot]
  );

  const value: ManifestContextValue = {
    manifest,
    loading,
    error,
    getRemoteById,
    getWidgetsForSlot,
    hasWidgetsInSlot,
    refreshManifest: loadManifest,
  };

  return <ManifestContext.Provider value={value}>{children}</ManifestContext.Provider>;
};

/**
 * Hook to access manifest context
 */
export const useManifest = (): ManifestContextValue => {
  const context = useContext(ManifestContext);
  if (!context) {
    throw new Error('useManifest must be used within ManifestProvider');
  }
  return context;
};

/**
 * Hook to get current page ID from URL
 * Helper for widgets to know which page they're on
 */
export const useCurrentPage = (): PageId => {
  const pathname = window.location.pathname;

  if (pathname === '/' || pathname === '/dashboard') return 'dashboard';
  if (pathname.startsWith('/employees')) return 'employees';
  if (pathname.startsWith('/leave')) return 'leave';
  if (pathname.startsWith('/attendance')) return 'attendance';
  if (pathname.startsWith('/payroll')) return 'payroll';

  return 'dashboard';
};
