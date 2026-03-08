import React, { useEffect, useState } from 'react';
import { Users, Calendar, Clock, TrendingUp } from 'lucide-react';
import { Card } from '../components/UI';
import { useTenant } from '../contexts/TenantContext';
import { employeeService, leaveService, attendanceService } from '../services/api';

interface Stats {
  totalEmployees: number;
  pendingLeaves: number;
  todayAttendance: number;
  avgHoursWorked: number;
}

const Dashboard: React.FC = () => {
  const { currentTenant } = useTenant();
  const [stats, setStats] = useState<Stats>({
    totalEmployees: 0,
    pendingLeaves: 0,
    todayAttendance: 0,
    avgHoursWorked: 0,
  });
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    loadDashboardData();
  }, [currentTenant.id]);

  const loadDashboardData = async () => {
    try {
      setLoading(true);
      const [employees, leaves, attendance] = await Promise.all([
        employeeService.getAll(),
        leaveService.getAll(),
        attendanceService.getAll(),
      ]);

      const pendingLeaves = leaves.filter((leave) => leave.status === 'PENDING' || leave.status === 'PENDING_NEXT_LEVEL').length;
      const today = new Date().toISOString().split('T')[0];
      const todayRecords = attendance.filter((att) => att.date === today);
      const avgHours =
        todayRecords.reduce((sum, att) => sum + (att.hoursWorked || 0), 0) / todayRecords.length ||
        0;

      setStats({
        totalEmployees: employees.length,
        pendingLeaves,
        todayAttendance: todayRecords.length,
        avgHoursWorked: Math.round(avgHours * 10) / 10,
      });
    } catch (error) {
      console.error('Failed to load dashboard data:', error);
    } finally {
      setLoading(false);
    }
  };

  const statCards = [
    {
      title: 'Total Employees',
      value: stats.totalEmployees,
      icon: <Users className="w-6 h-6" />,
      color: 'bg-primary-500',
    },
    {
      title: 'Pending Leave Requests',
      value: stats.pendingLeaves,
      icon: <Calendar className="w-6 h-6" />,
      color: 'bg-warning-500',
    },
    {
      title: 'Today\'s Attendance',
      value: stats.todayAttendance,
      icon: <Clock className="w-6 h-6" />,
      color: 'bg-success-500',
    },
    {
      title: 'Avg. Hours Worked',
      value: `${stats.avgHoursWorked}h`,
      icon: <TrendingUp className="w-6 h-6" />,
      color: 'bg-primary-500',
    },
  ];

  if (loading) {
    return (
      <div className="animate-pulse">
        <div className="h-8 bg-gray-200 rounded w-48 mb-6"></div>
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6">
          {[1, 2, 3, 4].map((i) => (
            <div key={i} className="h-32 bg-gray-200 rounded-lg"></div>
          ))}
        </div>
      </div>
    );
  }

  return (
    <div>
      <div className="mb-6">
        <h1 className="text-3xl font-bold text-gray-900">Dashboard</h1>
        <p className="text-gray-600 mt-1">
          Welcome to {currentTenant.name} - {currentTenant.industry}
        </p>
      </div>

      {/* Stats Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6 mb-8">
        {statCards.map((stat, index) => (
          <Card key={index} className="hover:shadow-lg transition-shadow">
            <div className="flex items-center justify-between">
              <div>
                <p className="text-sm font-medium text-gray-600">{stat.title}</p>
                <p className="text-3xl font-bold text-gray-900 mt-2">{stat.value}</p>
              </div>
              <div className={`${stat.color} text-white p-3 rounded-lg`}>{stat.icon}</div>
            </div>
          </Card>
        ))}
      </div>

      {/* Tenant-specific Information */}
      <Card>
        <h2 className="text-xl font-semibold text-gray-900 mb-4">
          Tenant-Specific Features
        </h2>
        <div className="space-y-3">
          <p className="text-gray-700">
            <span className="font-medium">Active Tenant:</span> {currentTenant.name}
          </p>
          <p className="text-gray-700">
            <span className="font-medium">Industry:</span> {currentTenant.industry}
          </p>
          <div>
            <p className="font-medium text-gray-700 mb-2">Enabled Features:</p>
            <div className="flex flex-wrap gap-2">
              {currentTenant.features.map((feature) => (
                <span
                  key={feature}
                  className="px-3 py-1 bg-primary-100 text-primary-700 rounded-full text-sm font-medium"
                >
                  {feature}
                </span>
              ))}
            </div>
          </div>
        </div>
      </Card>
    </div>
  );
};

export default Dashboard;
