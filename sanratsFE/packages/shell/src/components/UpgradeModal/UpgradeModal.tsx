/**
 * Upgrade Modal Component
 * 
 * PEERISI CONTRACT: Triggered when middleware returns 403 with 
 * CUSTOMIZATION_NOT_AUTHORIZED error code.
 * 
 * Listens to 'customization-unauthorized' custom event dispatched by API interceptor.
 */

import React, { useEffect, useState } from 'react';
import { Modal, Button } from '../UI';

interface CustomizationErrorDetail {
    customizationId?: string;
    tenantId?: string;
    message: string;
    requiredPlan?: string;
}

export const UpgradeModal: React.FC = () => {
    const [isOpen, setIsOpen] = useState(false);
    const [errorDetail, setErrorDetail] = useState<CustomizationErrorDetail | null>(null);

    useEffect(() => {
        const handleUnauthorized = (event: CustomEvent<CustomizationErrorDetail>) => {
            console.log('[UpgradeModal] Received customization-unauthorized event:', event.detail);
            setErrorDetail(event.detail);
            setIsOpen(true);
        };

        // Listen for customization unauthorized events
        window.addEventListener(
            'customization-unauthorized',
            handleUnauthorized as EventListener
        );

        return () => {
            window.removeEventListener(
                'customization-unauthorized',
                handleUnauthorized as EventListener
            );
        };
    }, []);

    const handleClose = () => {
        setIsOpen(false);
        setErrorDetail(null);
    };

    const handleUpgrade = () => {
        // In production, this would navigate to upgrade/billing page
        console.log('[UpgradeModal] User requested upgrade for plan:', errorDetail?.requiredPlan);
        alert(`Upgrade requested! In production, this would navigate to billing page for ${errorDetail?.requiredPlan || 'upgraded'} plan.`);
        handleClose();
    };

    return (
        <Modal
            isOpen={isOpen}
            onClose={handleClose}
            title="Feature Not Available"
            size="md"
        >
            <div className="space-y-4">
                <div className="flex items-start gap-3">
                    <div className="flex-shrink-0 w-10 h-10 bg-warning-100 rounded-full flex items-center justify-center">
                        <svg
                            className="w-6 h-6 text-warning-600"
                            fill="none"
                            stroke="currentColor"
                            viewBox="0 0 24 24"
                        >
                            <path
                                strokeLinecap="round"
                                strokeLinejoin="round"
                                strokeWidth={2}
                                d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z"
                            />
                        </svg>
                    </div>
                    <div className="flex-1">
                        <p className="text-gray-700 text-sm leading-relaxed">
                            {errorDetail?.message || 'This feature is not available in your current plan.'}
                        </p>
                        {errorDetail?.requiredPlan && (
                            <p className="mt-2 text-sm text-gray-500">
                                Required plan: <span className="font-semibold text-primary-600">{errorDetail.requiredPlan}</span>
                            </p>
                        )}
                    </div>
                </div>

                <div className="bg-gray-50 border border-gray-200 rounded-lg p-3">
                    <p className="text-xs text-gray-500">
                        <strong>Debug Info (Development Only)</strong>
                        <br />
                        Customization ID: {errorDetail?.customizationId || 'N/A'}
                        <br />
                        Tenant ID: {errorDetail?.tenantId || 'N/A'}
                    </p>
                </div>

                <div className="flex space-x-3 pt-2">
                    <Button onClick={handleUpgrade} className="flex-1">
                        Upgrade Plan
                    </Button>
                    <Button variant="secondary" onClick={handleClose} className="flex-1">
                        Maybe Later
                    </Button>
                </div>
            </div>
        </Modal>
    );
};

export default UpgradeModal;
