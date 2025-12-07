import React, { createContext, useContext, useState, useEffect, ReactNode } from 'react';
import type { Tenant, TenantId } from '@sanrats/types';
import { storage } from '@sanrats/utils';

interface TenantContextValue {
  currentTenant: Tenant;
  allTenants: Tenant[];
  switchTenant: (tenantId: TenantId) => void;
  hasFeature: (feature: string) => boolean;
}

const TENANTS: Tenant[] = [
  {
    id: 'tenant-a',
    name: 'Tech Company',
    industry: 'Technology',
    features: ['onboarding', 'commission', 'project-approval'],
    primaryColor: '#3b82f6',
  },
  {
    id: 'tenant-b',
    name: 'Healthcare',
    industry: 'Healthcare',
    features: ['license-verification'],
    primaryColor: '#10b981',
  },
  {
    id: 'tenant-c',
    name: 'Manufacturing',
    industry: 'Manufacturing',
    features: ['leave-eligibility'],
    primaryColor: '#f59e0b',
  },
];

const TenantContext = createContext<TenantContextValue | undefined>(undefined);

interface TenantProviderProps {
  children: ReactNode;
}

export const TenantProvider: React.FC<TenantProviderProps> = ({ children }) => {
  const [currentTenant, setCurrentTenant] = useState<Tenant>(() => {
    const savedTenantId = storage.get<TenantId>('currentTenantId');
    return TENANTS.find((t) => t.id === savedTenantId) || TENANTS[0];
  });

  useEffect(() => {
    storage.set('currentTenantId', currentTenant.id);
    // Set X-Tenant-ID for API calls
    document.documentElement.setAttribute('data-tenant-id', currentTenant.id);
  }, [currentTenant]);

  const switchTenant = (tenantId: TenantId) => {
    const tenant = TENANTS.find((t) => t.id === tenantId);
    if (tenant) {
      setCurrentTenant(tenant);
    }
  };

  const hasFeature = (feature: string): boolean => {
    return currentTenant.features.includes(feature);
  };

  const value: TenantContextValue = {
    currentTenant,
    allTenants: TENANTS,
    switchTenant,
    hasFeature,
  };

  return <TenantContext.Provider value={value}>{children}</TenantContext.Provider>;
};

export const useTenant = (): TenantContextValue => {
  const context = useContext(TenantContext);
  if (!context) {
    throw new Error('useTenant must be used within a TenantProvider');
  }
  return context;
};
