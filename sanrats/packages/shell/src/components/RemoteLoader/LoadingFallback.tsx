import React from 'react';
import { Loader2 } from 'lucide-react';

interface LoadingFallbackProps {
  moduleName?: string;
}

/**
 * Loading Fallback for Remote Components
 *
 * Displays while the remote micro-frontend module is being loaded.
 */
const LoadingFallback: React.FC<LoadingFallbackProps> = ({ moduleName }) => {
  return (
    <div className="flex items-center justify-center p-8">
      <div className="text-center">
        <Loader2 className="w-8 h-8 text-primary-600 animate-spin mx-auto mb-3" />
        <p className="text-sm text-gray-600">
          {moduleName ? `Loading ${moduleName}...` : 'Loading module...'}
        </p>
      </div>
    </div>
  );
};

export default LoadingFallback;
