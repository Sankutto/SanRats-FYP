/**
 * Manifest Service (Performance-Optimized)
 *
 * Provides tenant manifests with aggressive caching strategy:
 * 1. IndexedDB cache (5-10ms reads)
 * 2. Stale-while-revalidate pattern
 * 3. Version-based invalidation
 *
 * Performance Impact: 300ms network → 5ms cache read (60x faster)
 *
 * Research Principle: Demonstrates integration contract between Component 1 and Component 2
 */

import type { TenantManifest, TenantId } from '@sanrats/types';
import { delay } from './mockData';
import { dbCache } from '../utils/indexedDBCache';
import { performanceMonitor } from '../utils/performanceMonitoring';

const MANIFEST_VERSION = '1.1.0'; // Increment to invalidate all caches
const CACHE_TTL = 5000; // 5 seconds — short TTL so admin-portal toggles reflect quickly during demos

// Middleware base URL: where binding-registry data lives. The shell asks the
// middleware which customizations are currently *active* for a tenant and
// filters its widget set accordingly. This is what makes admin-UI toggles
// drive the live shell.
const MIDDLEWARE_BASE_URL =
  (typeof window !== 'undefined' &&
    (window as unknown as { __MIDDLEWARE_URL__?: string }).__MIDDLEWARE_URL__) ||
  'http://localhost:8080';

/**
 * Mock Tenant Manifests
 * These demonstrate the three research scenarios:
 * 1. Component Swap (Employees page) - Different widgets per tenant
 * 2. Feature Existence (Payroll page) - Feature only exists for Tenant A
 * 3. Multi-Step Workflow (Leave page) - Different workflow for Tenant A
 */
const MOCK_MANIFESTS: Record<TenantId, TenantManifest> = {
  'tenant-a': {
    tenantId: 'tenant-a',
    tenantName: 'Tech Company',
    theme: {
      primaryColor: '#3B82F6',
      secondaryColor: '#10B981',
    },
    remotes: [
      {
        id: 'tech-onboarding-v1',
        scope: 'techOnboarding',
        url: 'http://localhost:3001/remoteEntry.js',
        exposedModules: ['./OnboardingWorkflow'],
        version: '1.0.0',
        customizationId: 'cust-tech-onboarding-001',
        apiVersion: '1.0.0',
      },
      {
        id: 'tech-commission-v1',
        scope: 'techCommission',
        url: 'http://localhost:3003/remoteEntry.js',
        exposedModules: ['./CommissionCalculation'],
        version: '1.0.0',
        customizationId: 'cust-tech-commission-001',
        apiVersion: '1.0.0',
      },
      {
        id: 'tech-project-approval-v1',
        scope: 'techProjectApproval',
        url: 'http://localhost:3005/remoteEntry.js',
        exposedModules: ['./ProjectBasedApproval'],
        version: '1.0.0',
        customizationId: 'cust-tech-project-approval-001',
        apiVersion: '1.0.0',
      },
    ],
    layout: {
      pages: {
        dashboard: {
          slots: {},
        },
        employees: {
          slots: {
            // Scenario 1: Component Swap
            // Tech Company shows onboarding widget
            'employee-header-widget': [
              {
                id: 'widget-onboarding-tech',
                remoteId: 'tech-onboarding-v1',
                module: './OnboardingWorkflow',
                order: 1,
                props: {},
                customizationId: 'cust-tech-onboarding-001',
                apiVersion: '1.0.0',
              },
            ],
          },
        },
        payroll: {
          slots: {
            // Scenario 2: Feature Existence
            // Commission calculator ONLY exists for Tech Company
            'payroll-calculator': [
              {
                id: 'widget-commission-tech',
                remoteId: 'tech-commission-v1',
                module: './CommissionCalculation',
                order: 1,
                props: {},
                customizationId: 'cust-tech-commission-001',
                apiVersion: '1.0.0',
              },
            ],
          },
        },
        leave: {
          slots: {
            // Scenario 3: Multi-Step Workflow
            // Tech Company has project-based approval as second step
            'leave-approval-workflow': [
              {
                id: 'widget-project-approval-tech',
                remoteId: 'tech-project-approval-v1',
                module: './ProjectBasedApproval',
                order: 1,
                props: {
                  workflowType: 'project-based',
                },
                customizationId: 'cust-tech-project-approval-001',
                apiVersion: '1.0.0',
              },
            ],
          },
        },
        attendance: {
          slots: {},
        },
      },
    },
  },

  'tenant-b': {
    tenantId: 'tenant-b',
    tenantName: 'Healthcare',
    theme: {
      primaryColor: '#10B981',
      secondaryColor: '#3B82F6',
    },
    remotes: [
      {
        id: 'healthcare-license-v1',
        scope: 'healthcareLicense',
        url: 'http://localhost:3002/remoteEntry.js',
        exposedModules: ['./LicenseVerification'],
        version: '1.0.0',
        customizationId: 'cust-healthcare-license-001',
        apiVersion: '1.0.0',
      },
    ],
    layout: {
      pages: {
        dashboard: {
          slots: {},
        },
        employees: {
          slots: {
            // Scenario 1: Component Swap
            // Healthcare shows license verification widget
            'employee-header-widget': [
              {
                id: 'widget-license-healthcare',
                remoteId: 'healthcare-license-v1',
                module: './LicenseVerification',
                order: 1,
                props: {},
                customizationId: 'cust-healthcare-license-001',
                apiVersion: '1.0.0',
              },
            ],
          },
        },
        payroll: {
          slots: {
            // Scenario 2: Feature Existence
            // NO commission calculator for Healthcare
          },
        },
        leave: {
          slots: {
            // Scenario 3: Multi-Step Workflow
            // Healthcare has standard 1-step approval (no remote widget)
          },
        },
        attendance: {
          slots: {},
        },
      },
    },
  },

  'tenant-c': {
    tenantId: 'tenant-c',
    tenantName: 'Manufacturing',
    theme: {
      primaryColor: '#F59E0B',
      secondaryColor: '#EF4444',
    },
    remotes: [
      {
        id: 'manufacturing-leave-v1',
        scope: 'manufacturingLeave',
        url: 'http://localhost:3004/remoteEntry.js',
        exposedModules: ['./LeaveEligibility'],
        version: '1.0.0',
        customizationId: 'cust-manufacturing-leave-001',
        apiVersion: '1.0.0',
      },
    ],
    layout: {
      pages: {
        dashboard: {
          slots: {},
        },
        employees: {
          slots: {
            // Scenario 1: Component Swap
            // Manufacturing shows leave eligibility widget
            'employee-header-widget': [
              {
                id: 'widget-leave-eligibility-manufacturing',
                remoteId: 'manufacturing-leave-v1',
                module: './LeaveEligibility',
                order: 1,
                props: {},
                customizationId: 'cust-manufacturing-leave-001',
                apiVersion: '1.0.0',
              },
            ],
          },
        },
        payroll: {
          slots: {
            // Scenario 2: Feature Existence
            // NO commission calculator for Manufacturing
          },
        },
        leave: {
          slots: {
            // Scenario 3: Multi-Step Workflow
            // Manufacturing has standard 1-step approval (no remote widget)
          },
        },
        attendance: {
          slots: {},
        },
      },
    },
  },
};

/**
 * Fetch the set of customization IDs that are currently active for the
 * given tenant according to the binding registry. Returns null if the
 * registry is unreachable so the caller can fall back to the full
 * (unfiltered) manifest rather than show a blank UI.
 */
async function fetchActiveCustomizationIds(tenantId: TenantId): Promise<Set<string> | null> {
  try {
    const url = `${MIDDLEWARE_BASE_URL}/admin/api/v1/bindings?tenant_id=${encodeURIComponent(tenantId)}`;
    const res = await fetch(url, { headers: { Accept: 'application/json' } });
    if (!res.ok) {
      console.warn(`[Manifest Service] Bindings fetch returned ${res.status} for ${tenantId}`);
      return null;
    }
    const bindings = (await res.json()) as Array<{
      customization_id: string;
      is_active: boolean;
    }>;
    const active = new Set(
      bindings.filter((b) => b.is_active).map((b) => b.customization_id),
    );
    return active;
  } catch (err) {
    console.warn(`[Manifest Service] Bindings fetch failed for ${tenantId}:`, err);
    return null;
  }
}

/**
 * Apply binding-registry filter to a manifest: drop any widget whose
 * customizationId is not in the active set. Remotes that no longer back
 * any widget are also pruned so the shell does not preload them.
 */
function filterManifestByActiveBindings(
  manifest: TenantManifest,
  active: Set<string>,
): TenantManifest {
  const filteredPages: TenantManifest['layout']['pages'] = {} as TenantManifest['layout']['pages'];

  for (const [pageId, page] of Object.entries(manifest.layout.pages)) {
    const filteredSlots: typeof page.slots = {};
    for (const [slotId, widgets] of Object.entries(page.slots)) {
      const kept = widgets.filter((w) =>
        w.customizationId ? active.has(w.customizationId) : true,
      );
      if (kept.length > 0) {
        filteredSlots[slotId] = kept;
      }
    }
    filteredPages[pageId as keyof typeof manifest.layout.pages] = { slots: filteredSlots };
  }

  // Compute the set of remote IDs still in use after filtering.
  const usedRemoteIds = new Set<string>();
  for (const page of Object.values(filteredPages)) {
    for (const widgets of Object.values(page.slots)) {
      for (const w of widgets) usedRemoteIds.add(w.remoteId);
    }
  }
  const filteredRemotes = manifest.remotes.filter((r) => usedRemoteIds.has(r.id));

  return {
    ...manifest,
    remotes: filteredRemotes,
    layout: { pages: filteredPages },
  };
}

/**
 * Fetches manifest from network. Starts from the local widget catalogue
 * (representing all customizations the platform offers a tenant) and
 * filters it down to only the customizations whose bindings are
 * currently active in the middleware registry. This is what makes the
 * admin portal's enable/disable toggles drive what the shell renders.
 */
async function fetchManifestFromNetwork(tenantId: TenantId): Promise<TenantManifest> {
  await delay(50);
  const baseManifest = MOCK_MANIFESTS[tenantId];
  if (!baseManifest) {
    throw new Error(`Manifest not found for tenant: ${tenantId}`);
  }

  const active = await fetchActiveCustomizationIds(tenantId);
  if (!active) {
    // Registry unreachable — render the full manifest so the demo still works.
    console.log('[Manifest Service] Falling back to full manifest (registry unreachable)');
    return baseManifest;
  }

  const filtered = filterManifestByActiveBindings(baseManifest, active);
  console.log(
    `[Manifest Service] Filtered manifest for ${tenantId}: ` +
      `${filtered.remotes.length}/${baseManifest.remotes.length} remotes active`,
  );
  return filtered;
}

/**
 * Manifest Service (Performance-Optimized)
 */
export const manifestService = {
  /**
   * Get manifest with stale-while-revalidate strategy
   *
   * Flow:
   * 1. Check IndexedDB cache (5-10ms)
   * 2. If found & valid → return immediately
   * 3. If found but stale → return stale + revalidate in background
   * 4. If not found → fetch from network
   */
  getManifest: async (tenantId: TenantId): Promise<TenantManifest> => {
    const startTime = performance.now();

    try {
      // Step 1: Try cache first
      const cached = await dbCache.getManifest<TenantManifest>(tenantId);

      if (cached) {
        // Check version
        if (cached.version === MANIFEST_VERSION) {
          const loadTime = performance.now() - startTime;
          console.log(
            `[Manifest Service] Cache HIT for ${tenantId} (${loadTime.toFixed(2)}ms)`
          );

          // Performance: Track manifest load time
          performanceMonitor.trackManifestLoad(tenantId, loadTime, true);

          // Stale-while-revalidate: refresh in background if > 50% TTL elapsed
          const age = Date.now() - cached.timestamp;
          if (age > CACHE_TTL * 0.5) {
            console.log(`[Manifest Service] Background revalidation for ${tenantId}`);
            manifestService.revalidateManifest(tenantId).catch(console.error);
          }

          return cached.data;
        } else {
          console.log(`[Manifest Service] Cache INVALID (version mismatch) for ${tenantId}`);
          await dbCache.deleteManifest(tenantId);
        }
      }

      // Step 2: Cache miss - fetch from network
      console.log(`[Manifest Service] Cache MISS for ${tenantId} - fetching from network`);
      const manifest = await fetchManifestFromNetwork(tenantId);

      // Step 3: Store in cache
      await dbCache.setManifest(tenantId, manifest, MANIFEST_VERSION, CACHE_TTL);

      const loadTime = performance.now() - startTime;
      console.log(
        `[Manifest Service] Loaded manifest for ${tenantId} (${loadTime.toFixed(2)}ms)`
      );

      // Performance: Track manifest load time
      performanceMonitor.trackManifestLoad(tenantId, loadTime, false);

      return manifest;
    } catch (error) {
      console.error(`[Manifest Service] Error loading manifest for ${tenantId}:`, error);
      throw error;
    }
  },

  /**
   * Background revalidation (doesn't block UI)
   */
  revalidateManifest: async (tenantId: TenantId): Promise<void> => {
    try {
      const fresh = await fetchManifestFromNetwork(tenantId);
      await dbCache.setManifest(tenantId, fresh, MANIFEST_VERSION, CACHE_TTL);
      console.log(`[Manifest Service] Revalidated ${tenantId}`);
    } catch (error) {
      console.error(`[Manifest Service] Revalidation failed for ${tenantId}:`, error);
    }
  },

  /**
   * Preload manifests for all tenants (call on app init)
   */
  preloadAllManifests: async (): Promise<void> => {
    const tenants: TenantId[] = ['tenant-a', 'tenant-b', 'tenant-c'];

    console.log('[Manifest Service] Preloading all manifests');

    await Promise.all(
      tenants.map(async (tenantId) => {
        try {
          await manifestService.getManifest(tenantId);
        } catch (error) {
          console.error(`[Manifest Service] Failed to preload ${tenantId}:`, error);
        }
      })
    );

    console.log('[Manifest Service] All manifests preloaded');
  },

  /**
   * Clear all cached manifests (useful for debugging)
   */
  clearCache: async (): Promise<void> => {
    await dbCache.clearAll();
    console.log('[Manifest Service] Cache cleared');
  },
};
