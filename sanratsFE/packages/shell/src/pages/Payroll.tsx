import React, { useEffect, useState } from 'react';
import { DollarSign, TrendingUp } from 'lucide-react';
import { Card, Badge } from '../components/UI';
import WidgetSlot from '../components/WidgetSlot';
import { useTenant } from '../contexts/TenantContext';
import { useManifest } from '../contexts/ManifestContext';
import { payrollService } from '../services/api';
import type { PayrollRecord } from '@sanrats/types';
import { formatCurrency } from '@sanrats/utils';

const Payroll: React.FC = () => {
  const { currentTenant } = useTenant();
  const { hasWidgetsInSlot } = useManifest();
  const [payrollRecords, setPayrollRecords] = useState<PayrollRecord[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    loadPayroll();
  }, [currentTenant.id]);

  const loadPayroll = async () => {
    try {
      setLoading(true);
      const data = await payrollService.getAll();
      setPayrollRecords(data);
    } catch (error) {
      console.error('Failed to load payroll:', error);
    } finally {
      setLoading(false);
    }
  };

  const getStatusVariant = (status: PayrollRecord['status']) => {
    const variants: Record<PayrollRecord['status'], 'success' | 'warning' | 'gray'> = {
      paid: 'success',
      processed: 'warning',
      draft: 'gray',
    };
    return variants[status];
  };

  return (
    <div>
      <div className="mb-6 flex items-center justify-between">
        <div>
          <h1 className="text-3xl font-bold text-gray-900">Payroll</h1>
          <p className="text-gray-600 mt-1">Manage compensation and payments</p>
        </div>
      </div>

      {/* SCENARIO 2: FEATURE EXISTENCE - Commission Calculator */}
      {/* RESEARCH-GRADE: Feature only exists if manifest defines it - no if/else */}
      {hasWidgetsInSlot('payroll', 'payroll-calculator') && (
        <div className="mb-6">
          <div className="flex items-center space-x-2 mb-3">
            <h2 className="text-2xl font-bold text-gray-900">Commission Calculator</h2>
            <span className="px-2 py-1 bg-primary-100 text-primary-700 rounded text-xs font-medium">
              Scenario 2: Feature Existence - Manifest-Driven
            </span>
          </div>
          <Card>
            <WidgetSlot slotId="payroll-calculator" />
          </Card>
        </div>
      )}

      {/* Payroll Summary Stats */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-6 mb-6">
        <Card>
          <div className="flex items-center justify-between">
            <div>
              <p className="text-sm font-medium text-gray-600">Total Payroll</p>
              <p className="text-2xl font-bold text-gray-900 mt-2">
                {formatCurrency(payrollRecords.reduce((sum, p) => sum + p.grossPay, 0))}
              </p>
            </div>
            <div className="bg-primary-100 p-3 rounded-lg">
              <DollarSign className="w-6 h-6 text-primary-600" />
            </div>
          </div>
        </Card>

        <Card>
          <div className="flex items-center justify-between">
            <div>
              <p className="text-sm font-medium text-gray-600">Net Payroll</p>
              <p className="text-2xl font-bold text-gray-900 mt-2">
                {formatCurrency(payrollRecords.reduce((sum, p) => sum + p.netPay, 0))}
              </p>
            </div>
            <div className="bg-success-100 p-3 rounded-lg">
              <TrendingUp className="w-6 h-6 text-success-600" />
            </div>
          </div>
        </Card>

        <Card>
          <div className="flex items-center justify-between">
            <div>
              <p className="text-sm font-medium text-gray-600">Employees Paid</p>
              <p className="text-2xl font-bold text-gray-900 mt-2">{payrollRecords.length}</p>
            </div>
            <div className="bg-warning-100 p-3 rounded-lg">
              <DollarSign className="w-6 h-6 text-warning-600" />
            </div>
          </div>
        </Card>
      </div>

      {/* Payroll Records Table */}
      <Card padding={false}>
        <div className="p-6 border-b border-gray-200">
          <h3 className="text-lg font-semibold text-gray-900">Payroll Records</h3>
        </div>
        {loading ? (
          <div className="p-8 text-center">
            <div className="animate-spin w-8 h-8 border-4 border-primary-600 border-t-transparent rounded-full mx-auto"></div>
          </div>
        ) : payrollRecords.length === 0 ? (
          <div className="p-8 text-center text-gray-500">No payroll records available</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full">
              <thead className="bg-gray-50 border-b border-gray-200">
                <tr>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Employee</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Period</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Basic Salary</th>
                  {hasWidgetsInSlot('payroll', 'payroll-calculator') && (
                    <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Commission</th>
                  )}
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Gross Pay</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Net Pay</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Status</th>
                </tr>
              </thead>
              <tbody className="bg-white divide-y divide-gray-200">
                {payrollRecords.map((record) => (
                  <tr key={record.id} className="hover:bg-gray-50">
                    <td className="px-6 py-4 whitespace-nowrap text-sm font-medium text-gray-900">
                      {record.employeeName}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap text-sm text-gray-900">{record.period}</td>
                    <td className="px-6 py-4 whitespace-nowrap text-sm text-gray-900">
                      {formatCurrency(record.basicSalary)}
                    </td>
                    {hasWidgetsInSlot('payroll', 'payroll-calculator') && (
                      <td className="px-6 py-4 whitespace-nowrap text-sm text-success-600 font-medium">
                        {record.commission ? formatCurrency(record.commission) : '-'}
                      </td>
                    )}
                    <td className="px-6 py-4 whitespace-nowrap text-sm text-gray-900 font-medium">
                      {formatCurrency(record.grossPay)}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap text-sm text-primary-600 font-bold">
                      {formatCurrency(record.netPay)}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap">
                      <Badge variant={getStatusVariant(record.status)}>{record.status}</Badge>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      {/* Feature Demonstration Note */}
      {!hasWidgetsInSlot('payroll', 'payroll-calculator') && (
        <Card className="mt-6 bg-gray-50">
          <p className="text-sm text-gray-600">
            <span className="font-semibold">Note:</span> The Commission Calculator feature is not configured
            for {currentTenant.name}. This is controlled by the tenant manifest.
          </p>
        </Card>
      )}
    </div>
  );
};

export default Payroll;
