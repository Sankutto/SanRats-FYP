import React, { useEffect, useState } from 'react';
import { Plus, Calendar as CalendarIcon } from 'lucide-react';
import { Card, Button, Input, Modal, Badge } from '../components/UI';
import RemoteLoader from '../components/RemoteLoader';
import { useTenant } from '../contexts/TenantContext';
import { leaveService } from '../services/api';
import type { LeaveRequest, CreateLeaveRequestInput, LeaveType } from '@sanrats/types';
import { formatDate, calculateDaysBetween } from '@sanrats/utils';

const Leave: React.FC = () => {
  const { currentTenant, hasFeature } = useTenant();
  const [leaveRequests, setLeaveRequests] = useState<LeaveRequest[]>([]);
  const [loading, setLoading] = useState(true);
  const [isRequestModalOpen, setIsRequestModalOpen] = useState(false);

  // Multi-step workflow state (Scenario 3)
  const [workflowStep, setWorkflowStep] = useState(1);
  const [pendingLeaveData, setPendingLeaveData] = useState<LeaveRequest | null>(null);

  useEffect(() => {
    loadLeaveRequests();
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

  const handleLeaveRequest = async (data: CreateLeaveRequestInput) => {
    try {
      const newLeave = await leaveService.create(data);

      // SCENARIO 3: Multi-Step Workflow
      // For Tenant A (Tech Company), trigger project approval step
      if (currentTenant.id === 'tenant-a' && hasFeature('project-approval')) {
        setPendingLeaveData(newLeave);
        setWorkflowStep(2); // Move to step 2
        setIsRequestModalOpen(false);
      } else {
        // For other tenants, just close modal and refresh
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

  const getStatusVariant = (status: LeaveRequest['status']) => {
    switch (status) {
      case 'approved':
        return 'success';
      case 'rejected':
        return 'error';
      case 'pending':
        return 'warning';
      case 'cancelled':
        return 'gray';
      default:
        return 'gray';
    }
  };

  const getLeaveTypeColor = (type: LeaveType) => {
    const colors: Record<LeaveType, string> = {
      vacation: 'bg-blue-100 text-blue-800',
      sick: 'bg-red-100 text-red-800',
      personal: 'bg-purple-100 text-purple-800',
      unpaid: 'bg-gray-100 text-gray-800',
      parental: 'bg-green-100 text-green-800',
    };
    return colors[type];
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

      {/* SCENARIO 3: Multi-Step Workflow Indicator */}
      {workflowStep === 2 && pendingLeaveData && (
        <Card className="mb-6 border-2 border-warning-300 bg-warning-50">
          <div className="space-y-4">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-lg font-semibold text-warning-900">
                  Step 2: Project-Based Approval Required
                </h3>
                <p className="text-sm text-warning-700 mt-1">
                  Your leave request has been submitted. Please complete the project approval process below.
                </p>
              </div>
              <div className="text-right">
                <p className="text-xs text-warning-600">Workflow Step</p>
                <p className="text-2xl font-bold text-warning-900">2/2</p>
              </div>
            </div>

            {/* Load Project Approval Widget */}
            <div className="mt-4 bg-white rounded-lg p-4">
              <RemoteLoader
                moduleName="techProjectApproval/ProjectBasedApproval"
                props={{
                  employeeId: pendingLeaveData.employeeId,
                  onComplete: handleProjectApprovalComplete,
                }}
              />
            </div>
          </div>
        </Card>
      )}

      {/* Tenant-Specific Leave Eligibility Widget (Tenant C - Manufacturing) */}
      {hasFeature('leave-eligibility') && currentTenant.id === 'tenant-c' && (
        <div className="mb-6">
          <h2 className="text-xl font-semibold text-gray-900 mb-3">Leave Eligibility Check</h2>
          <Card>
            <RemoteLoader moduleName="manufacturingLeave/LeaveEligibility" />
          </Card>
        </div>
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
                      {leave.employeeName}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap">
                      <span
                        className={`px-2 py-1 rounded text-xs font-medium ${getLeaveTypeColor(
                          leave.leaveType
                        )}`}
                      >
                        {leave.leaveType}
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
                      {leave.days} days
                    </td>
                    <td className="px-6 py-4 text-sm text-gray-500 max-w-xs truncate">
                      {leave.reason}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap">
                      <Badge variant={getStatusVariant(leave.status)}>{leave.status}</Badge>
                      {leave.projectApprovalRequired && (
                        <div className="text-xs text-gray-500 mt-1">
                          Project approval: {leave.projectApprovalStatus || 'pending'}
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
  const [formData, setFormData] = useState<CreateLeaveRequestInput>({
    leaveType: 'vacation',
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
    onSubmit(formData);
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
            <option value="vacation">Vacation</option>
            <option value="sick">Sick Leave</option>
            <option value="personal">Personal</option>
            <option value="unpaid">Unpaid</option>
            <option value="parental">Parental</option>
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
