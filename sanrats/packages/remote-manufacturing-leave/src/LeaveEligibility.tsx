import React, { useState } from 'react';
import { CalendarDays, Clock, Factory, AlertTriangle, CheckCircle, XCircle } from 'lucide-react';
import type { RemoteComponentProps } from '@sanrats/types';

interface LeaveBalance {
  type: string;
  total: number;
  used: number;
  remaining: number;
}

const LeaveEligibility: React.FC<RemoteComponentProps> = ({ tenantId, employeeId }) => {
  const [employeeData] = useState({
    seniorityYears: 8,
    currentShift: 'Day Shift (7am - 3pm)',
    unionMember: true,
  });

  const [productionSchedule] = useState({
    isHighProductionPeriod: true,
    highProductionStartDate: '2025-10-15',
    highProductionEndDate: '2025-11-30',
    currentLoad: 92,
  });

  const [leaveBalances] = useState<LeaveBalance[]>([
    { type: 'Annual Leave', total: 20, used: 8, remaining: 12 },
    { type: 'Sick Leave', total: 10, used: 2, remaining: 8 },
    { type: 'Personal Days', total: 5, used: 1, remaining: 4 },
  ]);

  const [requestedDays, setRequestedDays] = useState<number>(3);
  const [checkEligibility, setCheckEligibility] = useState(false);

  // Union Rules
  const unionRules = {
    minSeniorityForExtendedLeave: 5,
    maxConsecutiveDays: employeeData.seniorityYears >= 5 ? 10 : 5,
    requiresAdvanceNotice: productionSchedule.isHighProductionPeriod ? 30 : 14,
  };

  const handleCheckEligibility = () => {
    setCheckEligibility(true);
  };

  const isEligible = () => {
    if (!checkEligibility) return null;

    const hasEnoughBalance = leaveBalances[0].remaining >= requestedDays;
    const withinConsecutiveLimit = requestedDays <= unionRules.maxConsecutiveDays;
    const meetsUnionSeniority = employeeData.seniorityYears >= unionRules.minSeniorityForExtendedLeave || requestedDays <= 5;

    return hasEnoughBalance && withinConsecutiveLimit && meetsUnionSeniority;
  };

  const eligibilityStatus = isEligible();

  const getEligibilityIssues = () => {
    const issues = [];

    if (leaveBalances[0].remaining < requestedDays) {
      issues.push('Insufficient leave balance');
    }

    if (requestedDays > unionRules.maxConsecutiveDays) {
      issues.push(`Exceeds maximum consecutive days (${unionRules.maxConsecutiveDays} days)`);
    }

    if (employeeData.seniorityYears < unionRules.minSeniorityForExtendedLeave && requestedDays > 5) {
      issues.push('Seniority requirement not met for extended leave');
    }

    return issues;
  };

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between mb-4">
        <div>
          <h3 className="text-lg font-semibold text-gray-900">Leave Eligibility Checker</h3>
          <p className="text-sm text-gray-600">Employee ID: {employeeId || 'N/A'}</p>
        </div>
        <CalendarDays className="w-8 h-8 text-primary-600" />
      </div>

      {/* Union Rules Section */}
      <div className="bg-primary-50 border-2 border-primary-300 rounded-lg p-4">
        <div className="flex items-start space-x-3 mb-3">
          <Factory className="w-5 h-5 text-primary-600 mt-0.5" />
          <div className="flex-1">
            <h4 className="font-semibold text-primary-900 mb-2">Union Rules & Requirements</h4>
            <div className="space-y-2 text-sm">
              <div className="flex items-center justify-between">
                <span className="text-primary-700">Seniority Years:</span>
                <span className="font-semibold text-primary-900">{employeeData.seniorityYears} years</span>
              </div>
              <div className="flex items-center justify-between">
                <span className="text-primary-700">Max Consecutive Days:</span>
                <span className="font-semibold text-primary-900">{unionRules.maxConsecutiveDays} days</span>
              </div>
              <div className="flex items-center justify-between">
                <span className="text-primary-700">Required Advance Notice:</span>
                <span className="font-semibold text-primary-900">{unionRules.requiresAdvanceNotice} days</span>
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* Production Schedule Info */}
      <div className={`border-2 rounded-lg p-4 ${
        productionSchedule.isHighProductionPeriod
          ? 'bg-warning-50 border-warning-300'
          : 'bg-success-50 border-success-300'
      }`}>
        <div className="flex items-start space-x-3">
          <AlertTriangle className={`w-5 h-5 mt-0.5 ${
            productionSchedule.isHighProductionPeriod ? 'text-warning-600' : 'text-success-600'
          }`} />
          <div className="flex-1">
            <h4 className={`font-semibold mb-2 ${
              productionSchedule.isHighProductionPeriod ? 'text-warning-900' : 'text-success-900'
            }`}>
              Production Schedule Status
            </h4>
            <div className="space-y-2 text-sm">
              <div className="flex items-center justify-between">
                <span className={productionSchedule.isHighProductionPeriod ? 'text-warning-700' : 'text-success-700'}>
                  Current Shift:
                </span>
                <span className={`font-semibold ${
                  productionSchedule.isHighProductionPeriod ? 'text-warning-900' : 'text-success-900'
                }`}>
                  {employeeData.currentShift}
                </span>
              </div>
              <div className="flex items-center justify-between">
                <span className={productionSchedule.isHighProductionPeriod ? 'text-warning-700' : 'text-success-700'}>
                  Production Load:
                </span>
                <span className={`font-semibold ${
                  productionSchedule.isHighProductionPeriod ? 'text-warning-900' : 'text-success-900'
                }`}>
                  {productionSchedule.currentLoad}%
                </span>
              </div>
              {productionSchedule.isHighProductionPeriod && (
                <div className="mt-2 pt-2 border-t border-warning-300">
                  <p className="text-warning-800 font-medium">
                    High Production Period Active
                  </p>
                  <p className="text-xs text-warning-700 mt-1">
                    {productionSchedule.highProductionStartDate} to {productionSchedule.highProductionEndDate}
                  </p>
                </div>
              )}
            </div>
          </div>
        </div>
      </div>

      {/* Leave Balances */}
      <div className="bg-white rounded-lg border-2 border-gray-200 overflow-hidden">
        <div className="px-4 py-3 bg-gray-50 border-b border-gray-200">
          <h4 className="font-semibold text-gray-900">Remaining Leave Balances</h4>
        </div>
        <div className="divide-y divide-gray-200">
          {leaveBalances.map((balance) => (
            <div key={balance.type} className="px-4 py-3">
              <div className="flex items-center justify-between mb-2">
                <span className="text-sm font-medium text-gray-700">{balance.type}</span>
                <span className="text-sm font-bold text-gray-900">
                  {balance.remaining} of {balance.total} days
                </span>
              </div>
              <div className="w-full bg-gray-200 rounded-full h-2">
                <div
                  className={`h-2 rounded-full ${
                    balance.remaining / balance.total > 0.5
                      ? 'bg-success-600'
                      : balance.remaining / balance.total > 0.25
                      ? 'bg-warning-600'
                      : 'bg-error-600'
                  }`}
                  style={{ width: `${(balance.remaining / balance.total) * 100}%` }}
                />
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Leave Request Checker */}
      <div className="bg-white border-2 border-gray-200 rounded-lg p-4">
        <h4 className="font-semibold text-gray-900 mb-4">Check Leave Eligibility</h4>

        <div className="mb-4">
          <label className="block text-sm font-medium text-gray-700 mb-2">
            Requested Days
          </label>
          <input
            type="number"
            min="1"
            max="20"
            value={requestedDays}
            onChange={(e) => {
              setRequestedDays(Number(e.target.value));
              setCheckEligibility(false);
            }}
            className="w-full px-4 py-2 border-2 border-gray-300 rounded-lg focus:outline-none focus:border-primary-500"
          />
        </div>

        <button
          onClick={handleCheckEligibility}
          className="w-full py-3 bg-primary-600 text-white rounded-lg font-medium hover:bg-primary-700 transition-all"
        >
          Check Eligibility
        </button>
      </div>

      {/* Eligibility Result */}
      {checkEligibility && (
        <div className={`border-2 rounded-lg p-4 ${
          eligibilityStatus
            ? 'bg-success-50 border-success-300'
            : 'bg-error-50 border-error-300'
        }`}>
          <div className="flex items-start space-x-3">
            {eligibilityStatus ? (
              <CheckCircle className="w-6 h-6 text-success-600 mt-0.5" />
            ) : (
              <XCircle className="w-6 h-6 text-error-600 mt-0.5" />
            )}
            <div className="flex-1">
              <h4 className={`font-semibold mb-2 ${
                eligibilityStatus ? 'text-success-900' : 'text-error-900'
              }`}>
                {eligibilityStatus ? 'Leave Request Eligible' : 'Leave Request Not Eligible'}
              </h4>
              {eligibilityStatus ? (
                <p className="text-sm text-success-700">
                  Your request for {requestedDays} days meets all union and production requirements.
                  Please submit your request at least {unionRules.requiresAdvanceNotice} days in advance.
                </p>
              ) : (
                <div className="space-y-2">
                  <p className="text-sm text-error-700">
                    Your request does not meet the following requirements:
                  </p>
                  <ul className="list-disc list-inside space-y-1">
                    {getEligibilityIssues().map((issue, idx) => (
                      <li key={idx} className="text-sm text-error-700">{issue}</li>
                    ))}
                  </ul>
                </div>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default LeaveEligibility;
