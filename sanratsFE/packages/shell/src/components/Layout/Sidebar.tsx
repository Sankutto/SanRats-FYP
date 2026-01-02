import React from 'react';
import { NavLink } from 'react-router-dom';
import { LayoutDashboard, Users, Calendar, Clock, DollarSign, Activity } from 'lucide-react';
import { cn } from '@sanrats/utils';
import { createHoverPrefetchHandler } from '../../utils/remotePreloader';

interface NavItem {
  to: string;
  icon: React.ReactNode;
  label: string;
}

const navItems: NavItem[] = [
  {
    to: '/',
    icon: <LayoutDashboard className="w-5 h-5" />,
    label: 'Dashboard',
  },
  {
    to: '/employees',
    icon: <Users className="w-5 h-5" />,
    label: 'Employees',
  },
  {
    to: '/leave',
    icon: <Calendar className="w-5 h-5" />,
    label: 'Leave',
  },
  {
    to: '/attendance',
    icon: <Clock className="w-5 h-5" />,
    label: 'Attendance',
  },
  {
    to: '/payroll',
    icon: <DollarSign className="w-5 h-5" />,
    label: 'Payroll',
  },
  {
    to: '/diagnostics',
    // Using simple circle icon if Activity not imported, but instructed to use Activity in plan 
    // Wait, Sidebar doesn't import Activity. I need to add it to imports first.
    icon: <Activity className="w-5 h-5 text-red-400" />,
    label: 'Diagnostics',
  },
];

const Sidebar: React.FC = () => {
  return (
    <aside className="w-64 bg-gray-900 text-white h-[calc(100vh-4rem)] sticky top-16 flex flex-col">
      <nav className="flex-1 px-4 py-6 space-y-1">
        {navItems.map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            end={item.to === '/'}
            // Performance: Prefetch remotes when user hovers (predictive loading)
            onMouseEnter={createHoverPrefetchHandler(item.to)}
            className={({ isActive }) =>
              cn(
                'flex items-center space-x-3 px-4 py-3 rounded-lg transition-colors',
                isActive
                  ? 'bg-primary-600 text-white'
                  : 'text-gray-300 hover:bg-gray-800 hover:text-white'
              )
            }
          >
            {item.icon}
            <span className="font-medium">{item.label}</span>
          </NavLink>
        ))}
      </nav>

      {/* Footer */}
      <div className="px-4 py-4 border-t border-gray-800">
        <p className="text-xs text-gray-400">SanRats HRM v1.0.0</p>
        <p className="text-xs text-gray-500 mt-1">Micro-Frontend Architecture</p>
      </div>
    </aside>
  );
};

export default Sidebar;
