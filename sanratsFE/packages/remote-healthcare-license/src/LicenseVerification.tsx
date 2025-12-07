import React, { useState } from 'react';
import { Shield, CheckCircle2, AlertCircle, FileCheck } from 'lucide-react';
import type { RemoteComponentProps } from '@sanrats/types';

const LicenseVerification: React.FC<RemoteComponentProps> = ({ tenantId, employeeId }) => {
  const [formData, setFormData] = useState({
    licenseType: '',
    licenseNumber: '',
    issuingAuthority: '',
    expiryDate: '',
  });

  const [verificationStatus, setVerificationStatus] = useState<'idle' | 'pending' | 'verified' | 'failed'>('idle');
  const [backgroundCheckStarted, setBackgroundCheckStarted] = useState(false);

  const handleInputChange = (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) => {
    setFormData({
      ...formData,
      [e.target.name]: e.target.value,
    });
  };

  const handleVerifyLicense = () => {
    setVerificationStatus('pending');
    // Simulate verification process
    setTimeout(() => {
      setVerificationStatus('verified');
    }, 1500);
  };

  const handleInitiateBackgroundCheck = () => {
    setBackgroundCheckStarted(true);
  };

  const isFormComplete = formData.licenseType && formData.licenseNumber &&
                         formData.issuingAuthority && formData.expiryDate;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between mb-4">
        <div>
          <h3 className="text-lg font-semibold text-gray-900">Healthcare License Verification</h3>
          <p className="text-sm text-gray-600">Employee ID: {employeeId || 'N/A'}</p>
        </div>
        <Shield className="w-8 h-8 text-primary-600" />
      </div>

      {/* License Information Form */}
      <div className="space-y-4 bg-white p-6 rounded-lg border-2 border-gray-200">
        <div>
          <label className="block text-sm font-medium text-gray-700 mb-2">
            License Type
          </label>
          <select
            name="licenseType"
            value={formData.licenseType}
            onChange={handleInputChange}
            className="w-full px-4 py-2 border-2 border-gray-300 rounded-lg focus:outline-none focus:border-primary-500"
          >
            <option value="">Select License Type</option>
            <option value="rn">Registered Nurse (RN)</option>
            <option value="lpn">Licensed Practical Nurse (LPN)</option>
            <option value="md">Medical Doctor (MD)</option>
            <option value="do">Doctor of Osteopathy (DO)</option>
            <option value="pa">Physician Assistant (PA)</option>
            <option value="np">Nurse Practitioner (NP)</option>
          </select>
        </div>

        <div>
          <label className="block text-sm font-medium text-gray-700 mb-2">
            License Number
          </label>
          <input
            type="text"
            name="licenseNumber"
            value={formData.licenseNumber}
            onChange={handleInputChange}
            placeholder="Enter license number"
            className="w-full px-4 py-2 border-2 border-gray-300 rounded-lg focus:outline-none focus:border-primary-500"
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-gray-700 mb-2">
            Issuing Authority
          </label>
          <input
            type="text"
            name="issuingAuthority"
            value={formData.issuingAuthority}
            onChange={handleInputChange}
            placeholder="e.g., State Board of Nursing"
            className="w-full px-4 py-2 border-2 border-gray-300 rounded-lg focus:outline-none focus:border-primary-500"
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-gray-700 mb-2">
            Expiry Date
          </label>
          <input
            type="date"
            name="expiryDate"
            value={formData.expiryDate}
            onChange={handleInputChange}
            className="w-full px-4 py-2 border-2 border-gray-300 rounded-lg focus:outline-none focus:border-primary-500"
          />
        </div>

        <button
          onClick={handleVerifyLicense}
          disabled={!isFormComplete || verificationStatus === 'verified'}
          className={`w-full py-3 rounded-lg font-medium transition-all ${
            !isFormComplete || verificationStatus === 'verified'
              ? 'bg-gray-300 text-gray-500 cursor-not-allowed'
              : 'bg-primary-600 text-white hover:bg-primary-700'
          }`}
        >
          {verificationStatus === 'pending' ? 'Verifying...' : 'Verify License'}
        </button>
      </div>

      {/* Verification Status */}
      {verificationStatus === 'verified' && (
        <div className="bg-success-50 border-2 border-success-300 rounded-lg p-4">
          <div className="flex items-center space-x-3">
            <CheckCircle2 className="w-6 h-6 text-success-600" />
            <div className="flex-1">
              <p className="font-semibold text-success-900">License Verified Successfully</p>
              <p className="text-sm text-success-700">
                License #{formData.licenseNumber} is valid and active
              </p>
            </div>
          </div>
        </div>
      )}

      {/* Background Check Section */}
      {verificationStatus === 'verified' && (
        <div className="bg-white p-6 rounded-lg border-2 border-gray-200">
          <div className="flex items-center justify-between mb-4">
            <div className="flex items-center space-x-3">
              <FileCheck className="w-6 h-6 text-gray-700" />
              <h4 className="font-semibold text-gray-900">Background Check</h4>
            </div>
            {backgroundCheckStarted && (
              <span className="px-3 py-1 bg-warning-100 text-warning-800 text-sm font-medium rounded-full">
                In Progress
              </span>
            )}
          </div>

          {!backgroundCheckStarted ? (
            <button
              onClick={handleInitiateBackgroundCheck}
              className="w-full py-3 bg-primary-600 text-white rounded-lg font-medium hover:bg-primary-700 transition-all"
            >
              Initiate Background Check
            </button>
          ) : (
            <div className="space-y-3">
              <div className="flex items-center justify-between py-2">
                <span className="text-gray-700">Criminal Records Check</span>
                <CheckCircle2 className="w-5 h-5 text-success-600" />
              </div>
              <div className="flex items-center justify-between py-2">
                <span className="text-gray-700">Employment History</span>
                <CheckCircle2 className="w-5 h-5 text-success-600" />
              </div>
              <div className="flex items-center justify-between py-2">
                <span className="text-gray-700">Reference Verification</span>
                <div className="w-5 h-5 border-2 border-gray-300 border-t-primary-600 rounded-full animate-spin" />
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default LicenseVerification;
