/**
 * Upgrade Modal Component
 * 
 * Displays when middleware returns CUSTOMIZATION_NOT_AUTHORIZED (403).
 * Listens for the 'customization-not-authorized' event dispatched by api.ts.
 * 
 * Research Context: Demonstrates proper error handling for the Peerisi Contract
 */

import React, { useEffect, useState } from 'react';
import { AlertTriangle, X, ArrowUpCircle } from 'lucide-react';
import { Modal, Button } from '../UI';

interface UpgradeModalProps {
    /** Optional: Override default onClose behavior */
    onClose?: () => void;
    /** Optional: Custom upgrade action */
    onUpgrade?: (customizationId: string) => void;
}

interface UpgradeEventDetail {
    customizationId?: string;
    tenantId?: string;
    message?: string;
}

/**
 * UpgradeModal - Production-ready component for handling authorization errors
 * 
 * Automatically listens for 'customization-not-authorized' events from the API layer.
 * Displays a user-friendly modal prompting the user to upgrade their plan or contact support.
 */
export const UpgradeModal: React.FC<UpgradeModalProps> = ({
    onClose,
    onUpgrade,
}) => {
    const [isOpen, setIsOpen] = useState(false);
    const [errorDetails, setErrorDetails] = useState<UpgradeEventDetail | null>(null);

    useEffect(() => {
        const handleCustomizationError = (event: CustomEvent<UpgradeEventDetail>) => {
            console.log('[UpgradeModal] Received customization-not-authorized event:', event.detail);
            setErrorDetails(event.detail);
            setIsOpen(true);
        };

        // Listen for the event dispatched by api.ts
        window.addEventListener(
            'customization-not-authorized',
            handleCustomizationError as EventListener
        );

        return () => {
            window.removeEventListener(
                'customization-not-authorized',
                handleCustomizationError as EventListener
            );
        };
    }, []);

    const handleClose = () => {
        setIsOpen(false);
        setErrorDetails(null);
        onClose?.();
    };

    const handleUpgrade = () => {
        if (errorDetails?.customizationId) {
            onUpgrade?.(errorDetails.customizationId);
        }

        // Default behavior: redirect to pricing/upgrade page
        if (!onUpgrade) {
            console.log('[UpgradeModal] Redirecting to upgrade page...');
            // In production, this would be: window.location.href = '/pricing';
            alert('Upgrade flow would redirect to pricing page here.');
        }

        handleClose();
    };

    if (!isOpen) {
        return null;
    }

    return (
        <Modal
            isOpen={isOpen}
            onClose={handleClose}
            title=""
            size="md"
        >
            <div className="text-center">
                {/* Warning Icon */}
                <div className="mx-auto flex items-center justify-center w-16 h-16 rounded-full bg-warning-100 mb-4">
                    <AlertTriangle className="w-8 h-8 text-warning-600" />
                </div>

                {/* Title */}
                <h3 className="text-xl font-bold text-gray-900 mb-2">
                    Feature Not Available
                </h3>

                {/* Message */}
                <p className="text-gray-600 mb-4">
                    {errorDetails?.message ||
                        'This customization is not included in your current plan.'}
                </p>

                {/* Details (for debugging/support) */}
                {errorDetails?.customizationId && (
                    <div className="bg-gray-50 rounded-lg p-3 mb-4 text-left">
                        <p className="text-xs text-gray-500 mb-1">Details:</p>
                        <p className="text-sm font-mono text-gray-700">
                            Customization: {errorDetails.customizationId}
                        </p>
                        {errorDetails.tenantId && (
                            <p className="text-sm font-mono text-gray-700">
                                Tenant: {errorDetails.tenantId}
                            </p>
                        )}
                    </div>
                )}

                {/* Info Box */}
                <div className="bg-primary-50 border border-primary-200 rounded-lg p-4 mb-6">
                    <p className="text-sm text-primary-800">
                        <span className="font-semibold">Upgrade your plan</span> to unlock this
                        feature and access premium customizations for your organization.
                    </p>
                </div>

                {/* Action Buttons */}
                <div className="flex space-x-3">
                    <Button
                        variant="primary"
                        className="flex-1"
                        leftIcon={<ArrowUpCircle className="w-4 h-4" />}
                        onClick={handleUpgrade}
                    >
                        Upgrade Plan
                    </Button>
                    <Button
                        variant="secondary"
                        className="flex-1"
                        onClick={handleClose}
                    >
                        Maybe Later
                    </Button>
                </div>

                {/* Contact Support Link */}
                <p className="mt-4 text-sm text-gray-500">
                    Need help?{' '}
                    <a
                        href="mailto:support@sanrats.com"
                        className="text-primary-600 hover:text-primary-700 underline"
                    >
                        Contact Support
                    </a>
                </p>
            </div>
        </Modal>
    );
};

export default UpgradeModal;
