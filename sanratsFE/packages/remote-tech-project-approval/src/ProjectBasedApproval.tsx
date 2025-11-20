import React, { useState } from 'react';
import { Briefcase, Users, CheckCircle2, AlertCircle, ArrowRight } from 'lucide-react';
import type { RemoteComponentProps } from '@sanrats/types';

interface Project {
  id: string;
  name: string;
  status: 'active' | 'warning' | 'critical';
  coverage: number;
}

interface Task {
  id: string;
  projectId: string;
  description: string;
  priority: 'high' | 'medium' | 'low';
  assignedTo: string | null;
}

const ProjectBasedApproval: React.FC<RemoteComponentProps> = ({ tenantId, employeeId, onComplete }) => {
  const [projects] = useState<Project[]>([
    { id: 'PRJ001', name: 'API Gateway Upgrade', status: 'active', coverage: 85 },
    { id: 'PRJ002', name: 'Mobile App v2.0', status: 'warning', coverage: 60 },
    { id: 'PRJ003', name: 'Database Migration', status: 'critical', coverage: 40 },
  ]);

  const [tasks, setTasks] = useState<Task[]>([
    { id: 'T001', projectId: 'PRJ002', description: 'Code review for payment module', priority: 'high', assignedTo: null },
    { id: 'T002', projectId: 'PRJ002', description: 'Update unit tests', priority: 'medium', assignedTo: null },
    { id: 'T003', projectId: 'PRJ003', description: 'Monitor data integrity checks', priority: 'high', assignedTo: null },
    { id: 'T004', projectId: 'PRJ003', description: 'Update documentation', priority: 'low', assignedTo: null },
  ]);

  const [availableCovers] = useState([
    { id: 'EMP001', name: 'Sarah Chen' },
    { id: 'EMP002', name: 'Michael Rodriguez' },
    { id: 'EMP003', name: 'Emily Zhang' },
  ]);

  const [managerApproval, setManagerApproval] = useState({
    approved: false,
    notes: '',
  });

  const [approvalStep, setApprovalStep] = useState<'reassign' | 'manager' | 'complete'>('reassign');

  const handleTaskReassignment = (taskId: string, coverId: string) => {
    setTasks(tasks.map(task =>
      task.id === taskId
        ? { ...task, assignedTo: coverId }
        : task
    ));
  };

  const handleManagerApproval = () => {
    setManagerApproval({ ...managerApproval, approved: true });
    setApprovalStep('complete');
  };

  const handleCompleteApproval = () => {
    if (onComplete) {
      onComplete();
    }
  };

  const allTasksReassigned = tasks.every(task => task.assignedTo !== null);
  const canProceedToManager = allTasksReassigned;
  const canComplete = managerApproval.approved;

  const getProjectStatusColor = (status: string) => {
    switch (status) {
      case 'active':
        return 'text-success-700 bg-success-100';
      case 'warning':
        return 'text-warning-700 bg-warning-100';
      case 'critical':
        return 'text-error-700 bg-error-100';
      default:
        return 'text-gray-700 bg-gray-100';
    }
  };

  const getPriorityColor = (priority: string) => {
    switch (priority) {
      case 'high':
        return 'text-error-700 bg-error-100';
      case 'medium':
        return 'text-warning-700 bg-warning-100';
      case 'low':
        return 'text-gray-700 bg-gray-100';
      default:
        return 'text-gray-700 bg-gray-100';
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between mb-4">
        <div>
          <h3 className="text-lg font-semibold text-gray-900">Project-Based Leave Approval</h3>
          <p className="text-sm text-gray-600">Employee ID: {employeeId || 'N/A'}</p>
        </div>
        <Briefcase className="w-8 h-8 text-primary-600" />
      </div>

      {/* Progress Steps */}
      <div className="flex items-center justify-between mb-6">
        <div className="flex items-center space-x-2">
          <div className={`w-8 h-8 rounded-full flex items-center justify-center ${
            approvalStep === 'reassign' ? 'bg-primary-600 text-white' : 'bg-success-600 text-white'
          }`}>
            {approvalStep === 'reassign' ? '1' : <CheckCircle2 className="w-5 h-5" />}
          </div>
          <span className="text-sm font-medium text-gray-900">Reassign Tasks</span>
        </div>
        <ArrowRight className="w-5 h-5 text-gray-400" />
        <div className="flex items-center space-x-2">
          <div className={`w-8 h-8 rounded-full flex items-center justify-center ${
            approvalStep === 'manager'
              ? 'bg-primary-600 text-white'
              : approvalStep === 'complete'
              ? 'bg-success-600 text-white'
              : 'bg-gray-300 text-gray-600'
          }`}>
            {approvalStep === 'complete' ? <CheckCircle2 className="w-5 h-5" /> : '2'}
          </div>
          <span className="text-sm font-medium text-gray-900">Manager Approval</span>
        </div>
        <ArrowRight className="w-5 h-5 text-gray-400" />
        <div className="flex items-center space-x-2">
          <div className={`w-8 h-8 rounded-full flex items-center justify-center ${
            approvalStep === 'complete' ? 'bg-primary-600 text-white' : 'bg-gray-300 text-gray-600'
          }`}>
            3
          </div>
          <span className="text-sm font-medium text-gray-900">Complete</span>
        </div>
      </div>

      {/* Active Projects */}
      <div className="bg-white rounded-lg border-2 border-gray-200 overflow-hidden">
        <div className="px-4 py-3 bg-gray-50 border-b border-gray-200">
          <h4 className="font-semibold text-gray-900">Active Projects</h4>
        </div>
        <div className="divide-y divide-gray-200">
          {projects.map((project) => (
            <div key={project.id} className="px-4 py-4">
              <div className="flex items-center justify-between mb-2">
                <div className="flex items-center space-x-3">
                  <span className="text-sm font-medium text-gray-900">{project.name}</span>
                  <span className={`px-2 py-1 text-xs font-semibold rounded-full ${getProjectStatusColor(project.status)}`}>
                    {project.status}
                  </span>
                </div>
                <span className="text-sm font-semibold text-gray-700">{project.coverage}% coverage</span>
              </div>
              <div className="w-full bg-gray-200 rounded-full h-2">
                <div
                  className={`h-2 rounded-full ${
                    project.coverage >= 75
                      ? 'bg-success-600'
                      : project.coverage >= 50
                      ? 'bg-warning-600'
                      : 'bg-error-600'
                  }`}
                  style={{ width: `${project.coverage}%` }}
                />
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Task Reassignment */}
      {approvalStep === 'reassign' && (
        <div className="bg-white rounded-lg border-2 border-gray-200 overflow-hidden">
          <div className="px-4 py-3 bg-gray-50 border-b border-gray-200">
            <h4 className="font-semibold text-gray-900">Tasks to Reassign</h4>
          </div>
          <div className="divide-y divide-gray-200">
            {tasks.map((task) => {
              const project = projects.find(p => p.id === task.projectId);
              return (
                <div key={task.id} className="px-4 py-4">
                  <div className="flex items-start justify-between mb-3">
                    <div className="flex-1">
                      <div className="flex items-center space-x-2 mb-1">
                        <span className={`px-2 py-1 text-xs font-semibold rounded-full ${getPriorityColor(task.priority)}`}>
                          {task.priority}
                        </span>
                        <span className="text-xs text-gray-500">{project?.name}</span>
                      </div>
                      <p className="text-sm text-gray-900">{task.description}</p>
                    </div>
                  </div>
                  <div className="flex items-center space-x-2">
                    <Users className="w-4 h-4 text-gray-400" />
                    <select
                      value={task.assignedTo || ''}
                      onChange={(e) => handleTaskReassignment(task.id, e.target.value)}
                      className="flex-1 px-3 py-2 border-2 border-gray-300 rounded-lg focus:outline-none focus:border-primary-500 text-sm"
                    >
                      <option value="">Select team member...</option>
                      {availableCovers.map(cover => (
                        <option key={cover.id} value={cover.id}>{cover.name}</option>
                      ))}
                    </select>
                    {task.assignedTo && (
                      <CheckCircle2 className="w-5 h-5 text-success-600" />
                    )}
                  </div>
                </div>
              );
            })}
          </div>
          <div className="px-4 py-3 bg-gray-50 border-t border-gray-200">
            <button
              onClick={() => setApprovalStep('manager')}
              disabled={!canProceedToManager}
              className={`w-full py-3 rounded-lg font-medium transition-all ${
                canProceedToManager
                  ? 'bg-primary-600 text-white hover:bg-primary-700'
                  : 'bg-gray-300 text-gray-500 cursor-not-allowed'
              }`}
            >
              {canProceedToManager ? 'Proceed to Manager Approval' : 'Assign All Tasks to Continue'}
            </button>
          </div>
        </div>
      )}

      {/* Manager Approval Section */}
      {approvalStep === 'manager' && (
        <div className="bg-white rounded-lg border-2 border-gray-200 overflow-hidden">
          <div className="px-4 py-3 bg-gray-50 border-b border-gray-200">
            <h4 className="font-semibold text-gray-900">Manager Approval Required</h4>
          </div>
          <div className="p-4 space-y-4">
            <div className="bg-primary-50 border-2 border-primary-300 rounded-lg p-4">
              <div className="flex items-start space-x-3">
                <AlertCircle className="w-5 h-5 text-primary-600 mt-0.5" />
                <div>
                  <p className="text-sm font-medium text-primary-900 mb-1">
                    All tasks have been successfully reassigned
                  </p>
                  <p className="text-xs text-primary-700">
                    Manager approval is required to proceed with the leave request.
                  </p>
                </div>
              </div>
            </div>

            <div>
              <label className="block text-sm font-medium text-gray-700 mb-2">
                Manager Notes (Optional)
              </label>
              <textarea
                value={managerApproval.notes}
                onChange={(e) => setManagerApproval({ ...managerApproval, notes: e.target.value })}
                placeholder="Add any notes or conditions for approval..."
                rows={3}
                className="w-full px-4 py-2 border-2 border-gray-300 rounded-lg focus:outline-none focus:border-primary-500"
              />
            </div>

            <button
              onClick={handleManagerApproval}
              className="w-full py-3 bg-success-600 text-white rounded-lg font-medium hover:bg-success-700 transition-all"
            >
              Approve Leave Request
            </button>
          </div>
        </div>
      )}

      {/* Complete Approval */}
      {approvalStep === 'complete' && (
        <div className="space-y-4">
          <div className="bg-success-50 border-2 border-success-300 rounded-lg p-4">
            <div className="flex items-start space-x-3">
              <CheckCircle2 className="w-6 h-6 text-success-600 mt-0.5" />
              <div>
                <h4 className="font-semibold text-success-900 mb-1">
                  Leave Request Approved
                </h4>
                <p className="text-sm text-success-700">
                  All tasks have been reassigned and manager approval has been granted.
                </p>
                {managerApproval.notes && (
                  <div className="mt-3 pt-3 border-t border-success-300">
                    <p className="text-xs font-medium text-success-800 mb-1">Manager Notes:</p>
                    <p className="text-sm text-success-700">{managerApproval.notes}</p>
                  </div>
                )}
              </div>
            </div>
          </div>

          <button
            onClick={handleCompleteApproval}
            className="w-full py-3 bg-primary-600 text-white rounded-lg font-medium hover:bg-primary-700 transition-all"
          >
            Complete Approval Process
          </button>
        </div>
      )}
    </div>
  );
};

export default ProjectBasedApproval;
