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

const MANIFEST_VERSION = '1.0.0'; // Increment to invalidate all caches
const CACHE_TTL = 3600000; // 1 hour
const MANIFEST_STORAGE_KEY = 'sanrats_db_manifests';

/**
 * Mock Tenant Manifests
 * These demonstrate the three research scenarios:
 * 1. Component Swap (Employees page) - Different widgets per tenant
 * 2. Feature Existence (Payroll page) - Feature only exists for Tenant A
 * 3. Multi-Step Workflow (Leave page) - Different workflow for Tenant A
 */
const DEFAULT_MANIFESTS: Record<TenantId, TenantManifest> = {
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
        url: 'http://localhost:4001/remoteEntry.js',
        exposedModules: ['./OnboardingWorkflow'],
        version: '1.0.0',
        customizationId: 'cust-tech-onboarding-001',
        apiVersion: '1.0.0',
      },
      {
        id: 'tech-commission-v1',
        scope: 'techCommission',
        url: 'http://localhost:4003/remoteEntry.js',
        exposedModules: ['./CommissionCalculation'],
        version: '1.0.0',
        customizationId: 'cust-tech-commission-001',
        apiVersion: '1.0.0',
      },
      {
        id: 'tech-project-approval-v1',
        scope: 'techProjectApproval',
        url: 'http://localhost:4005/remoteEntry.js',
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
        url: 'http://localhost:4002/remoteEntry.js',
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
        url: 'http://localhost:4004/remoteEntry.js',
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

// ============================================================================
// Persistence — load manifests from localStorage or fall back to defaults
// ============================================================================
function loadManifests(): Record<TenantId, TenantManifest> {
  try {
    const stored = localStorage.getItem(MANIFEST_STORAGE_KEY);
    if (stored) return JSON.parse(stored);
  } catch { /* use defaults */ }
  return JSON.parse(JSON.stringify(DEFAULT_MANIFESTS));
}

function saveManifests(): void {
  try {
    localStorage.setItem(MANIFEST_STORAGE_KEY, JSON.stringify(MOCK_MANIFESTS));
  } catch { /* silent */ }
}

/** Live mutable manifests — Admin portal mutates these, manifest service reads them */
export const MOCK_MANIFESTS: Record<TenantId, TenantManifest> = loadManifests();

/** Reset manifests back to defaults */
export function resetManifests(): void {
  localStorage.removeItem(MANIFEST_STORAGE_KEY);
  for (const key of Object.keys(MOCK_MANIFESTS)) {
    delete MOCK_MANIFESTS[key as TenantId];
  }
  Object.assign(MOCK_MANIFESTS, JSON.parse(JSON.stringify(DEFAULT_MANIFESTS)));
}

/** Persist current manifests (call after any admin mutation) */
export function persistManifests(): void {
  saveManifests();
}

/**
 * Fetches manifest from network (without cache)
 */
async function fetchManifestFromNetwork(tenantId: TenantId): Promise<TenantManifest> {
  // Always use local manifests - they represent what the binding table would serve.
  // In production, this would fetch from the middleware manifest endpoint.
  await delay(50);
  const manifest = MOCK_MANIFESTS[tenantId];
  if (!manifest) {
    throw new Error(`Manifest not found for tenant: ${tenantId}`);
  }
  return manifest;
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
