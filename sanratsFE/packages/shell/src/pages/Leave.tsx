import React, { useEffect, useState } from 'react';
import { Plus, Calendar as CalendarIcon } from 'lucide-react';
import { Card, Button, Input, Modal, Badge } from '../components/UI';
import WidgetSlot from '../components/WidgetSlot';
import { useTenant } from '../contexts/TenantContext';
import { useManifest } from '../contexts/ManifestContext';
import { leaveService } from '../services/api';
import type {
  LeaveRequest,
  CreateLeaveRequestInput,
  LeaveType,
  LeaveStatus,
  LeaveBalance,
} from '@sanrats/types';
import { LEAVE_TYPE_LABELS, LEAVE_STATUS_LABELS } from '@sanrats/types';
import { formatDate, calculateDaysBetween } from '@sanrats/utils';

const Leave: React.FC = () => {
  const { currentTenant } = useTenant();
  const { hasWidgetsInSlot } = useManifest();
  const [leaveRequests, setLeaveRequests] = useState<LeaveRequest[]>([]);
  const [leaveBalances, setLeaveBalances] = useState<LeaveBalance[]>([]);
  const [loading, setLoading] = useState(true);
  const [isRequestModalOpen, setIsRequestModalOpen] = useState(false);

  // Multi-step workflow state (Scenario 3)
  const [workflowStep, setWorkflowStep] = useState(1);
  const [pendingLeaveData, setPendingLeaveData] = useState<LeaveRequest | null>(null);

  useEffect(() => {
    loadLeaveRequests();
    loadLeaveBalances();
  }, [currentTenant.id]);

  const loadLeaveRequests = async () => {
    try {
      setLoading(true);
      const data = await leaveService.getAll();
      setLeaveRequests(data);
    } catch (error) {
      console.error('Failed to load leave requests:', error);
    } finally {
      setLoading(false);
    }
  };

  const loadLeaveBalances = async () => {
    try {
      // Load balances for the current user (employeeId 1 in mock)
      // In real mode, this would use the authenticated user's employee ID
      const user = JSON.parse(localStorage.getItem('user') || '{}');
      const employeeId = Number(user?.id) || 1;
      const balances = await leaveService.getBalances(employeeId);
      setLeaveBalances(balances);
    } catch (error) {
      console.error('Failed to load leave balances:', error);
    }
  };

  const handleLeaveRequest = async (data: CreateLeaveRequestInput) => {
    try {
      const newLeave = await leaveService.create(data);

      // SCENARIO 3: Multi-Step Workflow - Manifest-driven
      // Check if leave-approval-workflow slot has widgets (indicates multi-step)
      if (hasWidgetsInSlot('leave', 'leave-approval-workflow')) {
        setPendingLeaveData(newLeave);
        setWorkflowStep(2); // Move to step 2
        setIsRequestModalOpen(false);
      } else {
        // Single-step workflow for tenants without approval widget
        await loadLeaveRequests();
        setIsRequestModalOpen(false);
      }
    } catch (error) {
      console.error('Failed to create leave request:', error);
    }
  };

  const handleProjectApprovalComplete = async () => {
    // Complete workflow, refresh data
    await loadLeaveRequests();
    setWorkflowStep(1);
    setPendingLeaveData(null);
  };

  const getStatusVariant = (status: LeaveStatus) => {
    switch (status) {
      case 'APPROVED':
        return 'success';
      case 'REJECTED':
        return 'error';
      case 'PENDING':
        return 'warning';
      case 'PENDING_NEXT_LEVEL':
        return 'warning';
      default:
        return 'gray';
    }
  };

  const getLeaveTypeColor = (type: LeaveType) => {
    const colors: Record<LeaveType, string> = {
      ANNUAL: 'bg-blue-100 text-blue-800',
      SICK: 'bg-red-100 text-red-800',
      PERSONAL: 'bg-purple-100 text-purple-800',
      MATERNITY: 'bg-green-100 text-green-800',
    };
    return colors[type] || 'bg-gray-100 text-gray-800';
  };

  const getBalanceBarColor = (available: number, total: number) => {
    const ratio = total > 0 ? available / total : 0;
    if (ratio > 0.5) return 'bg-green-500';
    if (ratio > 0.2) return 'bg-yellow-500';
    return 'bg-red-500';
  };

  return (
    <div>
      <div className="mb-6 flex items-center justify-between">
        <div>
          <h1 className="text-3xl font-bold text-gray-900">Leave Management</h1>
          <p className="text-gray-600 mt-1">Request and manage time off</p>
        </div>
        <Button leftIcon={<Plus className="w-4 h-4" />} onClick={() => setIsRequestModalOpen(true)}>
          Request Leave
        </Button>
      </div>

      {/* Leave Balance Summary */}
      {leaveBalances.length > 0 && (
        <div className="mb-6 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {leaveBalances.map((balance) => (
            <Card key={balance.id} className="p-4">
              <div className="flex items-center justify-between mb-2">
                <span className="text-sm font-medium text-gray-600">
                  {LEAVE_TYPE_LABELS[balance.leaveType as LeaveType] || balance.leaveType}
                </span>
                <span className="text-xs text-gray-400">{balance.year}</span>
              </div>
              <div className="text-2xl font-bold text-gray-900">
                {balance.availableBalance}
                <span className="text-sm font-normal text-gray-500"> / {balance.totalEntitlement}</span>
              </div>
              <div className="mt-2 w-full bg-gray-200 rounded-full h-2">
                <div
                  className={`h-2 rounded-full ${getBalanceBarColor(balance.availableBalance, balance.totalEntitlement)}`}
                  style={{ width: `${balance.totalEntitlement > 0 ? (balance.availableBalance / balance.totalEntitlement) * 100 : 0}%` }}
                />
              </div>
              <div className="mt-1 flex justify-between text-xs text-gray-500">
                <span>Used: {balance.usedDays}</span>
                {balance.pendingDays > 0 && <span>Pending: {balance.pendingDays}</span>}
                {balance.carriedOverDays > 0 && <span>Carried: {balance.carriedOverDays}</span>}
              </div>
            </Card>
          ))}
        </div>
      )}

      {/* SCENARIO 3: Multi-Step Workflow Indicator */}
      {/* RESEARCH-GRADE: Workflow triggered by manifest presence, not hardcoded logic */}
      {workflowStep === 2 && pendingLeaveData && (
        <Card className="mb-6 border-2 border-warning-300 bg-warning-50">
          <div className="space-y-4">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-lg font-semibold text-warning-900">
                  Step 2: Approval Workflow
                </h3>
                <p className="text-sm text-warning-700 mt-1">
                  Your leave request has been submitted. Complete the approval process below.
                </p>
                <span className="inline-block mt-2 px-2 py-1 bg-warning-200 text-warning-800 rounded text-xs font-medium">
                  Scenario 3: Multi-Step Workflow - Manifest-Driven
                </span>
              </div>
              <div className="text-right">
                <p className="text-xs text-warning-600">Workflow Step</p>
                <p className="text-2xl font-bold text-warning-900">
                  {pendingLeaveData.currentApprovalLevel + 1}/{pendingLeaveData.requiredApprovalLevels}
                </p>
              </div>
            </div>

            {/* Load Approval Widget Dynamically */}
            <div className="mt-4 bg-white rounded-lg p-4">
              <WidgetSlot
                slotId="leave-approval-workflow"
                widgetProps={{
                  employeeId: pendingLeaveData.employeeId,
                  leaveRequestId: pendingLeaveData.id,
                  onComplete: handleProjectApprovalComplete,
                }}
              />
            </div>
          </div>
        </Card>
      )}

      {/* Leave Requests Table */}
      <Card padding={false}>
        {loading ? (
          <div className="p-8 text-center">
            <div className="animate-spin w-8 h-8 border-4 border-primary-600 border-t-transparent rounded-full mx-auto"></div>
            <p className="mt-4 text-gray-600">Loading leave requests...</p>
          </div>
        ) : leaveRequests.length === 0 ? (
          <div className="p-8 text-center text-gray-500">
            No leave requests yet. Submit your first leave request!
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full">
              <thead className="bg-gray-50 border-b border-gray-200">
                <tr>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">
                    Employee
                  </th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">
                    Type
                  </th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">
                    Dates
                  </th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">
                    Days
                  </th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">
                    Reason
                  </th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">
                    Status
                  </th>
                </tr>
              </thead>
              <tbody className="bg-white divide-y divide-gray-200">
                {leaveRequests.map((leave) => (
                  <tr key={leave.id} className="hover:bg-gray-50">
                    <td className="px-6 py-4 whitespace-nowrap text-sm font-medium text-gray-900">
                      {leave.employeeName || `Employee #${leave.employeeId}`}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap">
                      <span
                        className={`px-2 py-1 rounded text-xs font-medium ${getLeaveTypeColor(
                          leave.leaveType
                        )}`}
                      >
                        {LEAVE_TYPE_LABELS[leave.leaveType] || leave.leaveType}
                      </span>
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap text-sm text-gray-500">
                      <div className="flex items-center space-x-2">
                        <CalendarIcon className="w-4 h-4" />
                        <span>
                          {formatDate(leave.startDate)} - {formatDate(leave.endDate)}
                        </span>
                      </div>
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap text-sm text-gray-900">
                      {leave.daysCount} days
                    </td>
                    <td className="px-6 py-4 text-sm text-gray-500 max-w-xs truncate">
                      {leave.reason}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap">
                      <Badge variant={getStatusVariant(leave.status)}>
                        {LEAVE_STATUS_LABELS[leave.status] || leave.status}
                      </Badge>
                      {leave.requiredApprovalLevels > 1 && leave.status === 'PENDING' && (
                        <div className="text-xs text-gray-500 mt-1">
                          Approval: {leave.currentApprovalLevel}/{leave.requiredApprovalLevels}
                        </div>
                      )}
                      {leave.status === 'PENDING_NEXT_LEVEL' && (
                        <div className="text-xs text-blue-600 mt-1">
                          Level {leave.currentApprovalLevel}/{leave.requiredApprovalLevels}
                        </div>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      {/* Request Leave Modal - Step 1 */}
      <LeaveRequestModal
        isOpen={isRequestModalOpen}
        onClose={() => setIsRequestModalOpen(false)}
        onSubmit={handleLeaveRequest}
      />
    </div>
  );
};

// Leave Request Modal Component
interface LeaveRequestModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSubmit: (data: CreateLeaveRequestInput) => void;
}

const LeaveRequestModal: React.FC<LeaveRequestModalProps> = ({ isOpen, onClose, onSubmit }) => {
  const [formData, setFormData] = useState({
    leaveType: 'ANNUAL' as LeaveType,
    startDate: '',
    endDate: '',
    reason: '',
  });

  const [calculatedDays, setCalculatedDays] = useState(0);

  useEffect(() => {
    if (formData.startDate && formData.endDate) {
      const days = calculateDaysBetween(formData.startDate, formData.endDate);
      setCalculatedDays(days);
    }
  }, [formData.startDate, formData.endDate]);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    // Get current user's employee ID
    const user = JSON.parse(localStorage.getItem('user') || '{}');
    const employeeId = Number(user?.id) || 1;

    onSubmit({
      employeeId,
      leaveType: formData.leaveType,
      startDate: formData.startDate,
      endDate: formData.endDate,
      reason: formData.reason,
    });
  };

  return (
    <Modal isOpen={isOpen} onClose={onClose} title="Request Leave" size="md">
      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">Leave Type</label>
          <select
            value={formData.leaveType}
            onChange={(e) => setFormData({ ...formData, leaveType: e.target.value as LeaveType })}
            className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
            required
          >
            <option value="ANNUAL">Annual Leave</option>
            <option value="SICK">Sick Leave</option>
            <option value="PERSONAL">Personal</option>
            <option value="MATERNITY">Maternity</option>
          </select>
        </div>

        <div className="grid grid-cols-2 gap-4">
          <Input
            label="Start Date"
            type="date"
            value={formData.startDate}
            onChange={(e) => setFormData({ ...formData, startDate: e.target.value })}
            required
          />
          <Input
            label="End Date"
            type="date"
            value={formData.endDate}
            onChange={(e) => setFormData({ ...formData, endDate: e.target.value })}
            required
            min={formData.startDate}
          />
        </div>

        {calculatedDays > 0 && (
          <div className="bg-primary-50 border border-primary-200 rounded-lg p-3">
            <p className="text-sm text-primary-800">
              Total: <span className="font-semibold">{calculatedDays} days</span>
            </p>
          </div>
        )}

        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">Reason</label>
          <textarea
            value={formData.reason}
            onChange={(e) => setFormData({ ...formData, reason: e.target.value })}
            rows={4}
            className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
            placeholder="Please provide a reason for your leave request..."
            required
          />
        </div>

        <div className="flex space-x-3 pt-4">
          <Button type="submit" className="flex-1">
            Submit Request
          </Button>
          <Button type="button" variant="secondary" onClick={onClose} className="flex-1">
            Cancel
          </Button>
        </div>
      </form>
    </Modal>
  );
};

export default Leave;
