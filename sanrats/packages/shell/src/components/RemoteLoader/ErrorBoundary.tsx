import React, { Component, ErrorInfo, ReactNode } from 'react';
import { AlertTriangle } from 'lucide-react';

interface Props {
  children: ReactNode;
  moduleName: string;
}

interface State {
  hasError: boolean;
  error?: Error;
}

/**
 * Error Boundary for Remote Components
 *
 * Catches errors from remote micro-frontends to prevent
 * the entire application from crashing.
 */
class ErrorBoundary extends Component<Props, State> {
  constructor(props: Props) {
    super(props);
    this.state = { hasError: false };
  }

  static getDerivedStateFromError(error: Error): State {
    return { hasError: true, error };
  }

  componentDidCatch(error: Error, errorInfo: ErrorInfo) {
    console.error('Remote Module Error:', {
      module: this.props.moduleName,
      error,
      errorInfo,
    });
  }

  render() {
    if (this.state.hasError) {
      return (
        <div className="p-6 bg-error-50 border-2 border-error-200 rounded-lg">
          <div className="flex items-start">
            <AlertTriangle className="w-6 h-6 text-error-600 mr-3 flex-shrink-0 mt-0.5" />
            <div className="flex-1">
              <h3 className="text-lg font-semibold text-error-900 mb-2">
                Remote Module Error
              </h3>
              <p className="text-sm text-error-700 mb-3">
                The module <code className="px-1.5 py-0.5 bg-error-100 rounded font-mono text-xs">
                  {this.props.moduleName}
                </code> encountered an error and couldn't be rendered.
              </p>
              {this.state.error && (
                <details className="text-xs text-error-600 mt-2">
                  <summary className="cursor-pointer font-medium hover:text-error-700">
                    View Error Details
                  </summary>
                  <pre className="mt-2 p-3 bg-error-100 rounded overflow-auto max-h-32">
                    {this.state.error.message}
                    {'\n\n'}
                    {this.state.error.stack}
                  </pre>
                </details>
              )}
              <button
                onClick={() => window.location.reload()}
                className="mt-4 px-4 py-2 bg-error-600 text-white rounded-lg hover:bg-error-700 transition-colors text-sm font-medium"
              >
                Reload Page
              </button>
            </div>
          </div>
        </div>
      );
    }

    return this.props.children;
  }
}

export default ErrorBoundary;
