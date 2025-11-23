/**
 * Manifest Service
 *
 * Provides tenant manifests that define UI composition.
 * In production, this would fetch from Component 2 (Middleware).
 * For PoC, we use mock data.
 *
 * Research Principle: Demonstrates integration contract between Component 1 and Component 2
 */

import type { TenantManifest, TenantId } from '@sanrats/types';
import { delay } from './mockData';
import { USE_MOCK_API } from './config';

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
      },
      {
        id: 'tech-commission-v1',
        scope: 'techCommission',
        url: 'http://localhost:3003/remoteEntry.js',
        exposedModules: ['./CommissionCalculation'],
        version: '1.0.0',
      },
      {
        id: 'tech-project-approval-v1',
        scope: 'techProjectApproval',
        url: 'http://localhost:3005/remoteEntry.js',
        exposedModules: ['./ProjectBasedApproval'],
        version: '1.0.0',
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
 * Fetches tenant manifest from API
 * In production: GET /api/manifests/{tenantId}
 */
export const manifestService = {
  /**
   * Get manifest for a specific tenant
   */
  getManifest: async (tenantId: TenantId): Promise<TenantManifest> => {
    if (USE_MOCK_API) {
      await delay(300); // Simulate network latency
      const manifest = MOCK_MANIFESTS[tenantId];
      if (!manifest) {
        throw new Error(`Manifest not found for tenant: ${tenantId}`);
      }
      console.log(`[Manifest Service] Loaded manifest for: ${tenantId}`);
      return manifest;
    }

    // Production: Fetch from middleware
    const response = await fetch(`/api/manifests/${tenantId}`);
    if (!response.ok) {
      throw new Error(`Failed to fetch manifest: ${response.statusText}`);
    }
    return response.json();
  },

  /**
   * Preload all manifests (optional optimization)
   */
  preloadAllManifests: async (): Promise<Record<TenantId, TenantManifest>> => {
    if (USE_MOCK_API) {
      await delay(500);
      console.log('[Manifest Service] Preloaded all manifests');
      return MOCK_MANIFESTS;
    }

    const response = await fetch('/api/manifests');
    if (!response.ok) {
      throw new Error(`Failed to preload manifests: ${response.statusText}`);
    }
    return response.json();
  },
};
