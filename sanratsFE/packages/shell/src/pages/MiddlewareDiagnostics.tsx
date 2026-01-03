import React, { useState, useEffect } from 'react';
import { Activity, Server, Shield, Globe, Play, Settings, RefreshCw, AlertTriangle, CheckCircle, XCircle } from 'lucide-react';
import { Card, Button, Badge } from '../components/UI';
import { useTenant } from '../contexts/TenantContext';
import { apiClient } from '../services/api'; // We'll need to export apiClient from services/api.ts or use a test function
import { USE_MOCK_API, API_CONFIG, GATEWAY_CONFIG } from '../services/config';
import { performanceMonitor } from '../utils/performanceMonitoring';

// Helper to get raw storage value safely
const getStoredMockMode = () => localStorage.getItem('USE_MOCK_API') !== 'false';

const MiddlewareDiagnostics: React.FC = () => {
    const { currentTenant } = useTenant();
    const [metrics, setMetrics] = useState<any[]>([]);
    const [lastRequestHeaders, setLastRequestHeaders] = useState<any>(null);
    const [connectivityStatus, setConnectivityStatus] = useState<'unknown' | 'success' | 'error'>('unknown');
    const [connectivityLatency, setConnectivityLatency] = useState<number>(0);
    const [mockMode, setMockMode] = useState(getStoredMockMode());
    const [loading, setLoading] = useState(false);

    useEffect(() => {
        // Poll for metrics every 2 seconds
        const interval = setInterval(() => {
            // @ts-ignore - Accessing private metrics for debug
            const recentMetrics = (performanceMonitor as any).metrics || [];
            setMetrics(recentMetrics.slice(-5).reverse()); // Show last 5
        }, 2000);
        return () => clearInterval(interval);
    }, []);

    const toggleMockMode = () => {
        const newValue = !mockMode;
        localStorage.setItem('USE_MOCK_API', String(newValue));
        setMockMode(newValue);
        window.location.reload(); // Reload to apply config changes
    };

    const runConnectivityTest = async () => {
        setLoading(true);
        setConnectivityStatus('unknown');
        const start = performance.now();
        try {
            // We use a direct fetch to inspect headers more easily, 
            // mimicking the interceptor logic if possible, or just trusting the interceptor.
            // For visual proof, we'll spy on the apiClient's interceptors by making a real call.

            // Make a call to a benign endpoint
            await apiClient.get('/health-check-or-similar-404');

            // If we reach here, connectivity is "good" (even if 404, the server responded)
            setConnectivityStatus('success');
        } catch (error: any) {
            // 404 is actually a success for connectivity purposes (server replied)
            if (error.response) {
                setConnectivityStatus('success');
                // Capture headers from the failed request's config if available
                setLastRequestHeaders(error.config?.headers);
            } else {
                setConnectivityStatus('error');
            }
        } finally {
            setConnectivityLatency(performance.now() - start);
            setLoading(false);
        }
    };

    const simulate403 = () => {
        // Dispatch the custom event directly to test the UI response
        window.dispatchEvent(new CustomEvent('customization-not-authorized', {
            detail: {
                customizationId: 'test-widget-v1',
                tenantId: currentTenant.id,
                message: 'Simulated strict security block for verification',
            }
        }));
    };

    return (
        <div className="space-y-6">
            <div className="flex items-center justify-between">
                <div>
                    <h1 className="text-3xl font-bold text-gray-900 flex items-center gap-3">
                        <Activity className="w-8 h-8 text-primary-600" />
                        Middleware Integration Diagnostics
                    </h1>
                    <p className="text-gray-600 mt-1">
                        Real-time verification of Research Blueprint & Security Contracts
                    </p>
                </div>
                <div className="flex items-center gap-4">
                    <div className="flex items-center gap-2 bg-gray-100 px-4 py-2 rounded-lg">
                        <span className="text-sm font-medium text-gray-600">Current Mode:</span>
                        <Badge variant={mockMode ? 'warning' : 'success'}>
                            {mockMode ? 'MOCK DATA' : 'REAL MIDDLEWARE'}
                        </Badge>
                    </div>
                    <Button
                        variant="secondary"
                        onClick={toggleMockMode}
                        leftIcon={<RefreshCw className="w-4 h-4" />}
                    >
                        Switch to {mockMode ? 'Real Network' : 'Mock Data'}
                    </Button>
                </div>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
                {/* CONTRACT VERIFICATION CARD */}
                <Card className="border-l-4 border-l-primary-500">
                    <h3 className="text-lg font-bold text-gray-900 mb-4 flex items-center gap-2">
                        <Shield className="w-5 h-5 text-primary-600" />
                        Security Contract Verification
                    </h3>
                    <div className="space-y-4">
                        <div className="bg-gray-50 p-4 rounded-md font-mono text-sm space-y-2">
                            <div className="flex justify-between border-b pb-2">
                                <span className="text-gray-500">Required Header</span>
                                <span className="text-gray-500">Current Value</span>
                            </div>
                            <div className="flex justify-between">
                                <span className="font-semibold text-purple-600">X-Tenant-ID</span>
                                <span>{currentTenant.id}</span>
                            </div>
                            <div className="flex justify-between">
                                <span className="font-semibold text-purple-600">X-Customization-ID</span>
                                <span className="text-gray-400 italic">(Dynamic per widget)</span>
                            </div>
                            <div className="flex justify-between">
                                <span className="font-semibold text-purple-600">X-API-Version</span>
                                <span>1.0.0</span>
                            </div>
                        </div>

                        <div className="pt-4 border-t">
                            <Button
                                onClick={simulate403}
                                className="w-full"
                                variant="error"
                                leftIcon={<AlertTriangle className="w-4 h-4" />}
                            >
                                Simulate 403 Forbidden (UI Trigger)
                            </Button>
                            <p className="text-xs text-gray-500 mt-2 text-center">
                                Proves "Upgrade Modal" appears when customization is unauthorized.
                            </p>
                        </div>
                    </div>
                </Card>

                {/* CONNECTIVITY CHECK CARD */}
                <Card className="border-l-4 border-l-blue-500">
                    <h3 className="text-lg font-bold text-gray-900 mb-4 flex items-center gap-2">
                        <Globe className="w-5 h-5 text-blue-600" />
                        Connectivity & CORS Check
                    </h3>

                    <div className="space-y-6">
                        <div className="flex items-center justify-between bg-gray-50 p-4 rounded-lg">
                            <div>
                                <p className="text-sm text-gray-500">Target Endpoint</p>
                                <code className="text-sm font-bold">
                                    {GATEWAY_CONFIG.enabled ? GATEWAY_CONFIG.url : API_CONFIG.baseURL}
                                </code>
                            </div>
                            <div className="text-right">
                                <p className="text-sm text-gray-500">Status</p>
                                {connectivityStatus === 'success' && <Badge variant="success">Connected</Badge>}
                                {connectivityStatus === 'error' && <Badge variant="error">Unreachable</Badge>}
                                {connectivityStatus === 'unknown' && <Badge variant="gray">Untested</Badge>}
                            </div>
                        </div>

                        <div className="flex items-center gap-4">
                            <Button
                                onClick={runConnectivityTest}
                                disabled={loading}
                                className="flex-1"
                                leftIcon={loading ? <RefreshCw className="w-4 h-4 animate-spin" /> : <Play className="w-4 h-4" />}
                            >
                                Run Handshake Test
                            </Button>
                            {connectivityLatency > 0 && (
                                <span className="text-sm font-mono text-gray-600">
                                    {connectivityLatency.toFixed(2)}ms
                                </span>
                            )}
                        </div>

                        {lastRequestHeaders && (
                            <div className="mt-4">
                                <p className="text-xs text-gray-500 mb-1">Last Request Headers (Captured):</p>
                                <pre className="text-xs bg-gray-900 text-green-400 p-3 rounded overflow-x-auto">
                                    {JSON.stringify(lastRequestHeaders, null, 2)}
                                </pre>
                            </div>
                        )}
                    </div>
                </Card>
            </div>

            {/* LIVE METRICS TABLE */}
            <Card>
                <h3 className="text-lg font-bold text-gray-900 mb-4 flex items-center gap-2">
                    <Server className="w-5 h-5 text-gray-700" />
                    Live Performance Metrics (Recent API Calls)
                </h3>
                <div className="overflow-x-auto">
                    {metrics.length === 0 ? (
                        <div className="text-center py-8 text-gray-500">
                            Waiting for incoming traffic...
                        </div>
                    ) : (
                        <table className="w-full text-sm text-left">
                            <thead className="bg-gray-50 text-gray-500">
                                <tr>
                                    <th className="px-4 py-2">Method</th>
                                    <th className="px-4 py-2">Endpoint</th>
                                    <th className="px-4 py-2">Status</th>
                                    <th className="px-4 py-2">Latency</th>
                                    <th className="px-4 py-2">Tenant Context</th>
                                </tr>
                            </thead>
                            <tbody className="divide-y">
                                {metrics.map((m, i) => (
                                    <tr key={i} className="hover:bg-gray-50">
                                        <td className="px-4 py-2 font-mono font-bold">{m.method || 'GET'}</td>
                                        <td className="px-4 py-2 font-mono text-blue-600">{m.endpoint || m.name || 'unknown'}</td>
                                        <td className="px-4 py-2">
                                            <Badge variant={(m.status || 200) >= 400 ? 'error' : 'success'}>{m.status || 200}</Badge>
                                        </td>
                                        <td className="px-4 py-2 font-mono">{(m.duration || m.value || 0).toFixed(2)}ms</td>
                                        <td className="px-4 py-2 text-xs text-gray-500">
                                            {m.context?.tenantId || '-'}
                                        </td>
                                    </tr>
                                ))}
                            </tbody>
                        </table>
                    )}
                </div>
            </Card>
        </div>
    );
};

export default MiddlewareDiagnostics;
