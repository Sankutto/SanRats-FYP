import React, { useState } from 'react';
import { CheckCircle2, Circle, Laptop, Github, Mail, MessageSquare } from 'lucide-react';
import type { RemoteComponentProps } from '@sanrats/types';

const OnboardingWorkflow: React.FC<RemoteComponentProps> = ({ tenantId, employeeId }) => {
  const [tasks, setTasks] = useState([
    { id: 'laptop', label: 'Laptop Provisioned', icon: <Laptop className="w-5 h-5" />, completed: false },
    { id: 'monitor', label: 'Monitor Setup', icon: <Laptop className="w-5 h-5" />, completed: false },
    { id: 'github', label: 'GitHub Account Created', icon: <Github className="w-5 h-5" />, completed: false },
    { id: 'email', label: 'Email Account Setup', icon: <Mail className="w-5 h-5" />, completed: false },
    { id: 'slack', label: 'Slack Invitation Sent', icon: <MessageSquare className="w-5 h-5" />, completed: false },
  ]);

  const toggleTask = (taskId: string) => {
    setTasks(tasks.map(task =>
      task.id === taskId ? { ...task, completed: !task.completed } : task
    ));
  };

  const completedCount = tasks.filter(t => t.completed).length;
  const progress = (completedCount / tasks.length) * 100;

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between mb-4">
        <div>
          <h3 className="text-lg font-semibold text-gray-900">Tech Onboarding Checklist</h3>
          <p className="text-sm text-gray-600">Employee ID: {employeeId || 'N/A'}</p>
        </div>
        <div className="text-right">
          <p className="text-sm text-gray-600">Progress</p>
          <p className="text-2xl font-bold text-primary-600">{completedCount}/{tasks.length}</p>
        </div>
      </div>

      {/* Progress Bar */}
      <div className="w-full bg-gray-200 rounded-full h-2 mb-6">
        <div
          className="bg-primary-600 h-2 rounded-full transition-all duration-300"
          style={{ width: `${progress}%` }}
        />
      </div>

      {/* Tasks List */}
      <div className="space-y-2">
        {tasks.map((task) => (
          <div
            key={task.id}
            onClick={() => toggleTask(task.id)}
            className={`flex items-center space-x-3 p-4 rounded-lg border-2 cursor-pointer transition-all ${
              task.completed
                ? 'bg-success-50 border-success-300'
                : 'bg-white border-gray-200 hover:border-primary-300'
            }`}
          >
            <div className="flex-shrink-0">
              {task.completed ? (
                <CheckCircle2 className="w-6 h-6 text-success-600" />
              ) : (
                <Circle className="w-6 h-6 text-gray-400" />
              )}
            </div>
            <div className="flex-1 flex items-center space-x-3">
              <div className={task.completed ? 'text-success-600' : 'text-gray-400'}>
                {task.icon}
              </div>
              <span
                className={`font-medium ${
                  task.completed ? 'text-success-900 line-through' : 'text-gray-900'
                }`}
              >
                {task.label}
              </span>
            </div>
          </div>
        ))}
      </div>

      {completedCount === tasks.length && (
        <div className="mt-6 p-4 bg-success-100 border-2 border-success-300 rounded-lg">
          <p className="text-success-800 font-medium text-center">
            🎉 Onboarding Complete! Welcome to the team!
          </p>
        </div>
      )}
    </div>
  );
};

export default OnboardingWorkflow;
