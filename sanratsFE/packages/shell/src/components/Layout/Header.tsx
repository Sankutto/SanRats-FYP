import React, { useState, useRef, useEffect } from 'react';
import { ChevronDown, LogOut, User, Building2 } from 'lucide-react';
import { useTenant } from '../../contexts/TenantContext';
import { useAuth } from '../../contexts/AuthContext';
import type { TenantId } from '@sanrats/types';

const Header: React.FC = () => {
  const { currentTenant, allTenants, switchTenant } = useTenant();
  const { user, logout } = useAuth();
  const [isTenantDropdownOpen, setIsTenantDropdownOpen] = useState(false);
  const [isUserDropdownOpen, setIsUserDropdownOpen] = useState(false);
  const tenantDropdownRef = useRef<HTMLDivElement>(null);
  const userDropdownRef = useRef<HTMLDivElement>(null);

  // Close dropdowns on outside click
  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      if (
        tenantDropdownRef.current &&
        !tenantDropdownRef.current.contains(event.target as Node)
      ) {
        setIsTenantDropdownOpen(false);
      }
      if (
        userDropdownRef.current &&
        !userDropdownRef.current.contains(event.target as Node)
      ) {
        setIsUserDropdownOpen(false);
      }
    };

    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const handleTenantSwitch = (tenantId: TenantId) => {
    switchTenant(tenantId);
    setIsTenantDropdownOpen(false);
  };

  return (
    <header className="bg-white border-b border-gray-200 h-16 flex items-center justify-between px-6 sticky top-0 z-40">
      {/* Logo and Title */}
      <div className="flex items-center">
        <div className="flex items-center space-x-3">
          <div
            className="w-8 h-8 rounded-lg flex items-center justify-center text-white font-bold text-lg"
            style={{ backgroundColor: currentTenant.primaryColor }}
          >
            S
          </div>
          <div>
            <h1 className="text-xl font-bold text-gray-900">SanRats HRM</h1>
            <p className="text-xs text-gray-500">{currentTenant.industry}</p>
          </div>
        </div>
      </div>

      {/* Right Side - Tenant Switcher and User Menu */}
      <div className="flex items-center space-x-4">
        {/* Tenant Switcher */}
        <div className="relative" ref={tenantDropdownRef}>
          <button
            onClick={() => setIsTenantDropdownOpen(!isTenantDropdownOpen)}
            className="flex items-center space-x-2 px-4 py-2 bg-gray-50 hover:bg-gray-100 rounded-lg transition-colors"
          >
            <Building2 className="w-4 h-4 text-gray-600" />
            <span className="text-sm font-medium text-gray-700">{currentTenant.name}</span>
            <ChevronDown
              className={`w-4 h-4 text-gray-500 transition-transform ${
                isTenantDropdownOpen ? 'rotate-180' : ''
              }`}
            />
          </button>

          {/* Tenant Dropdown */}
          {isTenantDropdownOpen && (
            <div className="absolute right-0 mt-2 w-56 bg-white rounded-lg shadow-lg border border-gray-200 py-2 animate-fade-in">
              <div className="px-3 py-2 border-b border-gray-100">
                <p className="text-xs font-medium text-gray-500 uppercase">Switch Tenant</p>
              </div>
              {allTenants.map((tenant) => (
                <button
                  key={tenant.id}
                  onClick={() => handleTenantSwitch(tenant.id)}
                  className={`w-full text-left px-4 py-2 hover:bg-gray-50 transition-colors flex items-center justify-between ${
                    currentTenant.id === tenant.id ? 'bg-gray-50' : ''
                  }`}
                >
                  <div>
                    <p className="text-sm font-medium text-gray-900">{tenant.name}</p>
                    <p className="text-xs text-gray-500">{tenant.industry}</p>
                  </div>
                  {currentTenant.id === tenant.id && (
                    <div
                      className="w-2 h-2 rounded-full"
                      style={{ backgroundColor: tenant.primaryColor }}
                    />
                  )}
                </button>
              ))}
            </div>
          )}
        </div>

        {/* User Menu */}
        <div className="relative" ref={userDropdownRef}>
          <button
            onClick={() => setIsUserDropdownOpen(!isUserDropdownOpen)}
            className="flex items-center space-x-2 hover:bg-gray-50 rounded-lg p-2 transition-colors"
          >
            {user?.avatar ? (
              <img src={user.avatar} alt={user.firstName} className="w-8 h-8 rounded-full" />
            ) : (
              <div className="w-8 h-8 rounded-full bg-primary-100 flex items-center justify-center">
                <User className="w-4 h-4 text-primary-600" />
              </div>
            )}
            <ChevronDown className="w-4 h-4 text-gray-500" />
          </button>

          {/* User Dropdown */}
          {isUserDropdownOpen && (
            <div className="absolute right-0 mt-2 w-56 bg-white rounded-lg shadow-lg border border-gray-200 py-2 animate-fade-in">
              <div className="px-4 py-3 border-b border-gray-100">
                <p className="text-sm font-medium text-gray-900">
                  {user?.firstName} {user?.lastName}
                </p>
                <p className="text-xs text-gray-500">{user?.email}</p>
                <p className="text-xs text-gray-400 mt-1 capitalize">{user?.role}</p>
              </div>
              <button
                onClick={logout}
                className="w-full text-left px-4 py-2 hover:bg-gray-50 transition-colors flex items-center space-x-2 text-error-600"
              >
                <LogOut className="w-4 h-4" />
                <span className="text-sm font-medium">Logout</span>
              </button>
            </div>
          )}
        </div>
      </div>
    </header>
  );
};

export default Header;
