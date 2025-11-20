import React, { useState } from 'react';
import { DollarSign, TrendingUp, Calculator, CheckCircle } from 'lucide-react';
import type { RemoteComponentProps } from '@sanrats/types';

interface Deal {
  id: string;
  clientName: string;
  dealValue: number;
  commissionRate: number;
  status: 'pending' | 'approved';
}

const CommissionCalculation: React.FC<RemoteComponentProps> = ({ tenantId, employeeId }) => {
  const [deals, setDeals] = useState<Deal[]>([
    {
      id: 'D001',
      clientName: 'TechCorp Solutions',
      dealValue: 125000,
      commissionRate: 0.08,
      status: 'approved',
    },
    {
      id: 'D002',
      clientName: 'Cloud Innovations Inc',
      dealValue: 85000,
      commissionRate: 0.10,
      status: 'approved',
    },
    {
      id: 'D003',
      clientName: 'DataSync Systems',
      dealValue: 200000,
      commissionRate: 0.07,
      status: 'pending',
    },
    {
      id: 'D004',
      clientName: 'AI Ventures',
      dealValue: 150000,
      commissionRate: 0.09,
      status: 'approved',
    },
  ]);

  const calculateCommission = (dealValue: number, rate: number): number => {
    return dealValue * rate;
  };

  const totalCommission = deals
    .filter(deal => deal.status === 'approved')
    .reduce((sum, deal) => sum + calculateCommission(deal.dealValue, deal.commissionRate), 0);

  const pendingCommission = deals
    .filter(deal => deal.status === 'pending')
    .reduce((sum, deal) => sum + calculateCommission(deal.dealValue, deal.commissionRate), 0);

  const formatCurrency = (amount: number): string => {
    return new Intl.NumberFormat('en-US', {
      style: 'currency',
      currency: 'USD',
    }).format(amount);
  };

  const formatPercentage = (rate: number): string => {
    return `${(rate * 100).toFixed(1)}%`;
  };

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between mb-4">
        <div>
          <h3 className="text-lg font-semibold text-gray-900">Sales Commission Calculator</h3>
          <p className="text-sm text-gray-600">Employee ID: {employeeId || 'N/A'}</p>
        </div>
        <Calculator className="w-8 h-8 text-primary-600" />
      </div>

      {/* Summary Cards */}
      <div className="grid grid-cols-2 gap-4">
        <div className="bg-success-50 border-2 border-success-300 rounded-lg p-4">
          <div className="flex items-center justify-between mb-2">
            <span className="text-sm font-medium text-success-700">Approved Commission</span>
            <CheckCircle className="w-5 h-5 text-success-600" />
          </div>
          <p className="text-2xl font-bold text-success-900">{formatCurrency(totalCommission)}</p>
          <p className="text-xs text-success-600 mt-1">
            {deals.filter(d => d.status === 'approved').length} deals closed
          </p>
        </div>

        <div className="bg-warning-50 border-2 border-warning-300 rounded-lg p-4">
          <div className="flex items-center justify-between mb-2">
            <span className="text-sm font-medium text-warning-700">Pending Commission</span>
            <TrendingUp className="w-5 h-5 text-warning-600" />
          </div>
          <p className="text-2xl font-bold text-warning-900">{formatCurrency(pendingCommission)}</p>
          <p className="text-xs text-warning-600 mt-1">
            {deals.filter(d => d.status === 'pending').length} deals pending
          </p>
        </div>
      </div>

      {/* Deals Table */}
      <div className="bg-white rounded-lg border-2 border-gray-200 overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full">
            <thead className="bg-gray-50">
              <tr>
                <th className="px-4 py-3 text-left text-xs font-semibold text-gray-700 uppercase tracking-wider">
                  Deal ID
                </th>
                <th className="px-4 py-3 text-left text-xs font-semibold text-gray-700 uppercase tracking-wider">
                  Client
                </th>
                <th className="px-4 py-3 text-right text-xs font-semibold text-gray-700 uppercase tracking-wider">
                  Deal Value
                </th>
                <th className="px-4 py-3 text-right text-xs font-semibold text-gray-700 uppercase tracking-wider">
                  Rate
                </th>
                <th className="px-4 py-3 text-right text-xs font-semibold text-gray-700 uppercase tracking-wider">
                  Commission
                </th>
                <th className="px-4 py-3 text-center text-xs font-semibold text-gray-700 uppercase tracking-wider">
                  Status
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-200">
              {deals.map((deal) => {
                const commission = calculateCommission(deal.dealValue, deal.commissionRate);
                return (
                  <tr key={deal.id} className="hover:bg-gray-50 transition-colors">
                    <td className="px-4 py-4 text-sm font-medium text-gray-900">
                      {deal.id}
                    </td>
                    <td className="px-4 py-4 text-sm text-gray-700">
                      {deal.clientName}
                    </td>
                    <td className="px-4 py-4 text-sm text-gray-900 text-right font-medium">
                      {formatCurrency(deal.dealValue)}
                    </td>
                    <td className="px-4 py-4 text-sm text-gray-700 text-right">
                      {formatPercentage(deal.commissionRate)}
                    </td>
                    <td className="px-4 py-4 text-sm font-semibold text-right">
                      <span className={deal.status === 'approved' ? 'text-success-700' : 'text-warning-700'}>
                        {formatCurrency(commission)}
                      </span>
                    </td>
                    <td className="px-4 py-4 text-center">
                      <span
                        className={`inline-flex px-2 py-1 text-xs font-semibold rounded-full ${
                          deal.status === 'approved'
                            ? 'bg-success-100 text-success-800'
                            : 'bg-warning-100 text-warning-800'
                        }`}
                      >
                        {deal.status}
                      </span>
                    </td>
                  </tr>
                );
              })}
            </tbody>
            <tfoot className="bg-gray-50">
              <tr>
                <td colSpan={4} className="px-4 py-4 text-sm font-semibold text-gray-900 text-right">
                  Total Commission:
                </td>
                <td className="px-4 py-4 text-sm font-bold text-primary-700 text-right">
                  {formatCurrency(totalCommission + pendingCommission)}
                </td>
                <td></td>
              </tr>
            </tfoot>
          </table>
        </div>
      </div>

      {/* Summary Info */}
      <div className="bg-primary-50 border-2 border-primary-300 rounded-lg p-4">
        <div className="flex items-start space-x-3">
          <DollarSign className="w-5 h-5 text-primary-600 mt-0.5" />
          <div>
            <p className="text-sm font-medium text-primary-900">Commission Summary</p>
            <p className="text-xs text-primary-700 mt-1">
              Based on {deals.length} total deals. Approved commissions are ready for payout.
              Pending deals require manager approval before commission is finalized.
            </p>
          </div>
        </div>
      </div>
    </div>
  );
};

export default CommissionCalculation;
