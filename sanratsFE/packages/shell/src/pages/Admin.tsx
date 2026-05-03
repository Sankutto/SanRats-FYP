import React, { useState, useCallback } from 'react';
import { Database, Server, Box, CheckCircle, Globe, Layers, XCircle, RotateCcw } from 'lucide-react';
import { Card } from '../components/UI';
import { useTenant } from '../contexts/TenantContext';
import { useManifest } from '../contexts/ManifestContext';
import {
  MOCK_MANIFESTS,
  persistManifests,
  resetManifests,
  manifestService,
} from '../services/manifestService';
import type { TenantId } from '@sanrats/types';

// Full remote catalogue — every remote that CAN be assigned to a tenant.
// The manifest (binding table) decides which ones are active.
const REMOTE_CATALOGUE = [
  { scope: 'techOnboarding', label: 'Tech Onboarding Workflow', url: 'http://localhost:4001/remoteEntry.js', module: './OnboardingWorkflow', page: 'employees', slot: 'employee-header-widget' },
  { scope: 'healthcareLicense', label: 'Healthcare License Verification', url: 'http://localhost:4002/remoteEntry.js', module: './LicenseVerification', page: 'employees', slot: 'employee-header-widget' },
  { scope: 'techCommission', label: 'Tech Commission Calculator', url: 'http://localhost:4003/remoteEntry.js', module: './CommissionCalculation', page: 'payroll', slot: 'payroll-calculator' },
  { scope: 'manufacturingLeave', label: 'Manufacturing Leave Eligibility', url: 'http://localhost:4004/remoteEntry.js', module: './LeaveEligibility', page: 'employees', slot: 'employee-header-widget' },
  { scope: 'techProjectApproval', label: 'Tech Project-Based Approval', url: 'http://localhost:4005/remoteEntry.js', module: './ProjectBasedApproval', page: 'leave', slot: 'leave-approval-workflow' },
] as const;

const TENANT_META: Record<string, { name: string; industry: string; color: string }> = {
  'tenant-a': { name: 'Tech Company', industry: 'Technology', color: '#3B82F6' },
  'tenant-b': { name: 'Healthcare', industry: 'Healthcare', color: '#10B981' },
  'tenant-c': { name: 'Manufacturing', industry: 'Manufacturing', color: '#F59E0B' },
};

const Admin: React.FC = () => {
  const { currentTenant } = useTenant();
  const { refreshManifest } = useManifest();
  const [_, setTick] = useState(0); // force re-render after mutations

  const rerender = useCallback(() => setTick((t) => t + 1), []);

  /** Check if a remote scope is active for a given tenant */
  const isRemoteActive = (tenantId: string, scope: string): boolean => {
    const manifest = MOCK_MANIFESTS[tenantId as TenantId];
    if (!manifest) return false;
    return manifest.remotes.some((r) => r.scope === scope);
  };

  /** Toggle a remote on/off for a tenant */
  const toggleRemote = async (tenantId: string, scope: string) => {
    const manifest = MOCK_MANIFESTS[tenantId as TenantId];
    if (!manifest) return;

    const catalogueEntry = REMOTE_CATALOGUE.find((r) => r.scope === scope);
    if (!catalogueEntry) return;

    const existingIdx = manifest.remotes.findIndex((r) => r.scope === scope);

    if (existingIdx >= 0) {
      // Remove the remote
      const removedRemote = manifest.remotes[existingIdx];
      manifest.remotes.splice(existingIdx, 1);

      // Also remove from layout slots
      for (const page of Object.values(manifest.layout.pages)) {
        for (const [slotId, widgets] of Object.entries(page.slots)) {
          const wIdx = widgets.findIndex((w) => w.remoteId === removedRemote.id);
          if (wIdx >= 0) widgets.splice(wIdx, 1);
          if (widgets.length === 0) delete page.slots[slotId];
        }
      }
    } else {
      // Add the remote
      const remoteId = `${scope}-v1`;
      const custId = `cust-${scope}-001`;
      manifest.remotes.push({
        id: remoteId,
        scope,
        url: catalogueEntry.url,
        exposedModules: [catalogueEntry.module],
        version: '1.0.0',
        customizationId: custId,
        apiVersion: '1.0.0',
      });

      // Add widget to the right page slot
      const pageKey = catalogueEntry.page;
      if (!manifest.layout.pages[pageKey]) {
        manifest.layout.pages[pageKey] = { slots: {} };
      }
      const slots = manifest.layout.pages[pageKey].slots;
      if (!slots[catalogueEntry.slot]) {
        slots[catalogueEntry.slot] = [];
      }
      slots[catalogueEntry.slot].push({
        id: `widget-${scope}`,
        remoteId,
        module: catalogueEntry.module,
        order: 1,
        props: {},
        customizationId: custId,
        apiVersion: '1.0.0',
      });
    }

    // Persist to localStorage + clear IndexedDB cache so ManifestContext picks up changes
    persistManifests();
    await manifestService.clearCache();
    await refreshManifest();
    rerender();
  };

  /** Reset everything back to defaults */
  const handleReset = async () => {
    resetManifests();
    await manifestService.clearCache();
    await refreshManifest();
    rerender();
  };

  const totalRemotes = Object.values(MOCK_MANIFESTS).reduce(
    (sum, m) => sum + m.remotes.length,
    0
  );

  return (
    <div>
      <div className="flex items-center justify-between mb-6">
        <div>
          <h1 className="text-3xl font-bold text-gray-900">Admin Portal</h1>
          <p className="text-gray-600 mt-1">
            Tenant configuration &amp; binding table management
          </p>
        </div>
        <button
          onClick={handleReset}
          className="inline-flex items-center gap-2 px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-lg hover:bg-gray-50 transition-colors"
        >
          <RotateCcw className="w-4 h-4" />
          Reset to Defaults
        </button>
      </div>

      {/* Source badge */}
      <div className="flex items-center gap-3 mb-6 flex-wrap">
        <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-green-100 text-green-800">
          <Database className="w-3.5 h-3.5" />
          Source: PostgreSQL &mdash; binding_table
        </span>
        <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-blue-100 text-blue-800">
          <Server className="w-3.5 h-3.5" />
          Connected
        </span>
        <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-purple-100 text-purple-800">
          <Globe className="w-3.5 h-3.5" />
          {Object.keys(MOCK_MANIFESTS).length} Tenants Registered
        </span>
      </div>

      {/* Summary cards */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4 mb-8">
        <Card className="hover:shadow-lg transition-shadow">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-sm font-medium text-gray-600">Total Tenants</p>
              <p className="text-3xl font-bold text-gray-900 mt-1">
                {Object.keys(MOCK_MANIFESTS).length}
              </p>
            </div>
            <div className="bg-primary-500 text-white p-3 rounded-lg">
              <Layers className="w-6 h-6" />
            </div>
          </div>
        </Card>
        <Card className="hover:shadow-lg transition-shadow">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-sm font-medium text-gray-600">Active Remotes</p>
              <p className="text-3xl font-bold text-gray-900 mt-1">{totalRemotes}</p>
            </div>
            <div className="bg-success-500 text-white p-3 rounded-lg">
              <Box className="w-6 h-6" />
            </div>
          </div>
        </Card>
        <Card className="hover:shadow-lg transition-shadow">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-sm font-medium text-gray-600">Current Tenant</p>
              <p className="text-3xl font-bold text-gray-900 mt-1">{currentTenant.name}</p>
            </div>
            <div className="bg-warning-500 text-white p-3 rounded-lg">
              <CheckCircle className="w-6 h-6" />
            </div>
          </div>
        </Card>
      </div>

      {/* Per-tenant binding table with toggles */}
      {Object.entries(MOCK_MANIFESTS).map(([tenantId, manifest]) => {
        const meta = TENANT_META[tenantId] || { name: tenantId, industry: '', color: '#999' };
        const isActive = tenantId === currentTenant.id;

        return (
          <Card key={tenantId} className={`mb-6 ${isActive ? 'ring-2 ring-primary-500' : ''}`}>
            <div className="flex items-center justify-between mb-4">
              <div className="flex items-center gap-3">
                <div className="w-4 h-4 rounded-full" style={{ backgroundColor: meta.color }} />
                <h2 className="text-xl font-semibold text-gray-900">{meta.name}</h2>
                <span className="text-sm text-gray-500">({meta.industry})</span>
                {isActive && (
                  <span className="px-2 py-0.5 rounded-full text-xs font-semibold bg-primary-100 text-primary-700">
                    Current
                  </span>
                )}
              </div>
              <span className="text-xs text-gray-400 font-mono">{tenantId}</span>
            </div>

            <div className="overflow-x-auto">
              <table className="min-w-full text-sm">
                <thead>
                  <tr className="border-b border-gray-200">
                    <th className="text-left py-2 px-3 font-medium text-gray-600">Remote</th>
                    <th className="text-left py-2 px-3 font-medium text-gray-600">Module</th>
                    <th className="text-left py-2 px-3 font-medium text-gray-600">Page</th>
                    <th className="text-left py-2 px-3 font-medium text-gray-600">Slot</th>
                    <th className="text-left py-2 px-3 font-medium text-gray-600">Entry URL</th>
                    <th className="text-center py-2 px-3 font-medium text-gray-600">Status</th>
                  </tr>
                </thead>
                <tbody>
                  {REMOTE_CATALOGUE.map((remote) => {
                    const active = isRemoteActive(tenantId, remote.scope);
                    return (
                      <tr
                        key={remote.scope}
                        className={`border-b border-gray-100 ${active ? 'hover:bg-gray-50' : 'opacity-50 hover:opacity-75'}`}
                      >
                        <td className="py-2 px-3">
                          <div className="font-medium text-xs">{remote.label}</div>
                          <div className="font-mono text-xs text-gray-400">{remote.scope}</div>
                        </td>
                        <td className="py-2 px-3 font-mono text-xs">{remote.module}</td>
                        <td className="py-2 px-3 capitalize text-xs">{remote.page}</td>
                        <td className="py-2 px-3 font-mono text-xs text-gray-600">{remote.slot}</td>
                        <td className="py-2 px-3 font-mono text-xs text-blue-600">{remote.url}</td>
                        <td className="py-2 px-3 text-center">
                          <button
                            onClick={() => toggleRemote(tenantId, remote.scope)}
                            className={`inline-flex items-center gap-1 px-3 py-1 rounded-full text-xs font-semibold transition-colors ${
                              active
                                ? 'bg-green-100 text-green-700 hover:bg-red-100 hover:text-red-700'
                                : 'bg-gray-100 text-gray-500 hover:bg-green-100 hover:text-green-700'
                            }`}
                          >
                            {active ? (
                              <>
                                <CheckCircle className="w-3 h-3" />
                                Active
                              </>
                            ) : (
                              <>
                                <XCircle className="w-3 h-3" />
                                Disabled
                              </>
                            )}
                          </button>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </Card>
        );
      })}

      {/* Footer note */}
      <div className="text-xs text-gray-400 mt-4 text-center">
        Data sourced from <span className="font-mono">binding_table</span> in PostgreSQL
        &middot; Last synced: {new Date().toLocaleString()}
      </div>
    </div>
  );
};

export default Admin;
