/**
 * Performance Monitoring Utility
 *
 * Tracks Web Vitals and custom performance metrics for research evaluation.
 *
 * Metrics Tracked:
 * - LCP (Largest Contentful Paint): Target < 2.5s
 * - FID (First Input Delay): Target < 100ms
 * - CLS (Cumulative Layout Shift): Target < 0.1
 * - TTFB (Time to First Byte): Target < 600ms
 * - Custom: Remote load times, manifest fetch times
 *
 * Usage: Call `initPerformanceMonitoring()` on app startup
 */

interface PerformanceMetric {
  name: string;
  value: number;
  rating: 'good' | 'needs-improvement' | 'poor';
  timestamp: number;
}

interface RemoteLoadMetric {
  remoteId: string;
  url: string;
  loadTime: number;
  timestamp: number;
}

interface ManifestLoadMetric {
  tenantId: string;
  loadTime: number;
  cacheHit: boolean;
  timestamp: number;
}

interface ApiCallMetric {
  endpoint: string;
  method: string;
  duration: number;
  status: number;
  headers: {
    tenantId?: string;
    customizationId?: string;
    apiVersion?: string;
  };
  timestamp: number;
}

class PerformanceMonitor {
  private metrics: PerformanceMetric[] = [];
  private remoteMetrics: RemoteLoadMetric[] = [];
  private manifestMetrics: ManifestLoadMetric[] = [];
  private apiMetrics: ApiCallMetric[] = [];
  private enabled: boolean = true;

  /**
   * Track Web Vitals metrics
   */
  trackWebVitals(): void {
    if (!this.enabled || typeof window === 'undefined') return;

    // Track LCP (Largest Contentful Paint)
    this.trackLCP();

    // Track FID (First Input Delay)
    this.trackFID();

    // Track CLS (Cumulative Layout Shift)
    this.trackCLS();

    // Track TTFB (Time to First Byte)
    this.trackTTFB();
  }

  private trackLCP(): void {
    try {
      const observer = new PerformanceObserver((list) => {
        const entries = list.getEntries();
        const lastEntry = entries[entries.length - 1] as any;

        const value = lastEntry.renderTime || lastEntry.loadTime;
        this.recordMetric('LCP', value, this.getLCPRating(value));
      });

      observer.observe({ type: 'largest-contentful-paint', buffered: true });
    } catch (error) {
      console.warn('[Performance Monitor] LCP tracking failed:', error);
    }
  }

  private trackFID(): void {
    try {
      const observer = new PerformanceObserver((list) => {
        const entries = list.getEntries();
        entries.forEach((entry: any) => {
          const value = entry.processingStart - entry.startTime;
          this.recordMetric('FID', value, this.getFIDRating(value));
        });
      });

      observer.observe({ type: 'first-input', buffered: true });
    } catch (error) {
      console.warn('[Performance Monitor] FID tracking failed:', error);
    }
  }

  private trackCLS(): void {
    try {
      let clsValue = 0;

      const observer = new PerformanceObserver((list) => {
        const entries = list.getEntries();
        entries.forEach((entry: any) => {
          if (!entry.hadRecentInput) {
            clsValue += entry.value;
            this.recordMetric('CLS', clsValue, this.getCLSRating(clsValue));
          }
        });
      });

      observer.observe({ type: 'layout-shift', buffered: true });
    } catch (error) {
      console.warn('[Performance Monitor] CLS tracking failed:', error);
    }
  }

  private trackTTFB(): void {
    try {
      const navEntry = performance.getEntriesByType('navigation')[0] as any;
      if (navEntry) {
        const value = navEntry.responseStart - navEntry.requestStart;
        this.recordMetric('TTFB', value, this.getTTFBRating(value));
      }
    } catch (error) {
      console.warn('[Performance Monitor] TTFB tracking failed:', error);
    }
  }

  /**
   * Track custom remote load time
   */
  trackRemoteLoad(remoteId: string, url: string, loadTime: number): void {
    if (!this.enabled) return;

    const metric: RemoteLoadMetric = {
      remoteId,
      url,
      loadTime,
      timestamp: Date.now(),
    };

    this.remoteMetrics.push(metric);

    console.log(
      `[Performance Monitor] Remote loaded: ${remoteId} (${loadTime.toFixed(2)}ms)`
    );
  }

  /**
   * Track manifest fetch performance
   */
  trackManifestLoad(
    tenantId: string,
    loadTime: number,
    cacheHit: boolean
  ): void {
    if (!this.enabled) return;

    const metric: ManifestLoadMetric = {
      tenantId,
      loadTime,
      cacheHit,
      timestamp: Date.now(),
    };

    this.manifestMetrics.push(metric);

    console.log(
      `[Performance Monitor] Manifest loaded: ${tenantId} (${loadTime.toFixed(2)}ms, cache: ${cacheHit})`
    );
  }

  /**
   * Track API call with middleware headers
   */
  trackApiCall(
    endpoint: string,
    method: string,
    duration: number,
    status: number,
    headers: { tenantId?: string; customizationId?: string; apiVersion?: string }
  ): void {
    if (!this.enabled) return;

    const metric: ApiCallMetric = {
      endpoint,
      method,
      duration,
      status,
      headers,
      timestamp: Date.now(),
    };

    this.apiMetrics.push(metric);

    console.log(
      `[Performance Monitor] API call: ${method} ${endpoint} (${duration.toFixed(2)}ms, status: ${status})`
    );
  }

  /**
   * Get performance summary for research metrics
   */
  getSummary(): {
    webVitals: PerformanceMetric[];
    remotes: RemoteLoadMetric[];
    manifests: ManifestLoadMetric[];
    apiCalls: ApiCallMetric[];
    averages: {
      lcp?: number;
      fid?: number;
      cls?: number;
      ttfb?: number;
      remoteLoad?: number;
      manifestLoad?: number;
      manifestCacheLoad?: number;
      apiCallDuration?: number;
    };
    middlewareIntegration: {
      totalApiCalls: number;
      callsWithTenantId: number;
      callsWithCustomizationId: number;
      callsWithApiVersion: number;
      headerComplianceRate: number;
    };
  } {
    const lcpMetrics = this.metrics.filter((m) => m.name === 'LCP');
    const fidMetrics = this.metrics.filter((m) => m.name === 'FID');
    const clsMetrics = this.metrics.filter((m) => m.name === 'CLS');
    const ttfbMetrics = this.metrics.filter((m) => m.name === 'TTFB');

    const cachedManifests = this.manifestMetrics.filter((m) => m.cacheHit);

    // Middleware integration stats
    const totalApiCalls = this.apiMetrics.length;
    const callsWithTenantId = this.apiMetrics.filter((m) => m.headers.tenantId).length;
    const callsWithCustomizationId = this.apiMetrics.filter((m) => m.headers.customizationId).length;
    const callsWithApiVersion = this.apiMetrics.filter((m) => m.headers.apiVersion).length;
    const headerComplianceRate = totalApiCalls > 0
      ? ((callsWithTenantId + callsWithCustomizationId + callsWithApiVersion) / (totalApiCalls * 3)) * 100
      : 0;

    return {
      webVitals: this.metrics,
      remotes: this.remoteMetrics,
      manifests: this.manifestMetrics,
      apiCalls: this.apiMetrics,
      averages: {
        lcp: this.average(lcpMetrics.map((m) => m.value)),
        fid: this.average(fidMetrics.map((m) => m.value)),
        cls: this.average(clsMetrics.map((m) => m.value)),
        ttfb: this.average(ttfbMetrics.map((m) => m.value)),
        remoteLoad: this.average(this.remoteMetrics.map((m) => m.loadTime)),
        manifestLoad: this.average(this.manifestMetrics.map((m) => m.loadTime)),
        manifestCacheLoad: this.average(cachedManifests.map((m) => m.loadTime)),
        apiCallDuration: this.average(this.apiMetrics.map((m) => m.duration)),
      },
      middlewareIntegration: {
        totalApiCalls,
        callsWithTenantId,
        callsWithCustomizationId,
        callsWithApiVersion,
        headerComplianceRate,
      },
    };
  }

  /**
   * Print performance report to console
   */
  printReport(): void {
    const summary = this.getSummary();

    console.group('📊 Performance Report');

    console.log('\n🌐 Web Vitals:');
    console.log(`  LCP: ${summary.averages.lcp?.toFixed(2) || 'N/A'}ms (target: < 2500ms)`);
    console.log(`  FID: ${summary.averages.fid?.toFixed(2) || 'N/A'}ms (target: < 100ms)`);
    console.log(`  CLS: ${summary.averages.cls?.toFixed(3) || 'N/A'} (target: < 0.1)`);
    console.log(`  TTFB: ${summary.averages.ttfb?.toFixed(2) || 'N/A'}ms (target: < 600ms)`);

    console.log('\n⚡ Custom Metrics:');
    console.log(`  Avg Remote Load: ${summary.averages.remoteLoad?.toFixed(2) || 'N/A'}ms`);
    console.log(`  Avg Manifest Load: ${summary.averages.manifestLoad?.toFixed(2) || 'N/A'}ms`);
    console.log(`  Avg Manifest Cache Load: ${summary.averages.manifestCacheLoad?.toFixed(2) || 'N/A'}ms`);
    console.log(`  Avg API Call Duration: ${summary.averages.apiCallDuration?.toFixed(2) || 'N/A'}ms`);

    console.log('\n🔗 Middleware Integration:');
    console.log(`  Total API Calls: ${summary.middlewareIntegration.totalApiCalls}`);
    console.log(`  Calls with X-Tenant-ID: ${summary.middlewareIntegration.callsWithTenantId}`);
    console.log(`  Calls with X-Customization-ID: ${summary.middlewareIntegration.callsWithCustomizationId}`);
    console.log(`  Calls with X-API-Version: ${summary.middlewareIntegration.callsWithApiVersion}`);
    console.log(`  Header Compliance Rate: ${summary.middlewareIntegration.headerComplianceRate.toFixed(1)}%`);

    console.log(`\n📈 Totals: ${this.metrics.length} web vitals, ${this.remoteMetrics.length} remotes, ${this.manifestMetrics.length} manifests, ${this.apiMetrics.length} API calls`);
    console.groupEnd();
  }

  /**
   * Export metrics for research analysis
   */
  exportMetrics(): string {
    return JSON.stringify(this.getSummary(), null, 2);
  }

  /**
   * Clear all metrics
   */
  clear(): void {
    this.metrics = [];
    this.remoteMetrics = [];
    this.manifestMetrics = [];
    this.apiMetrics = [];
  }

  /**
   * Enable/disable monitoring
   */
  setEnabled(enabled: boolean): void {
    this.enabled = enabled;
  }

  // Helper methods
  private recordMetric(
    name: string,
    value: number,
    rating: 'good' | 'needs-improvement' | 'poor'
  ): void {
    this.metrics.push({
      name,
      value,
      rating,
      timestamp: Date.now(),
    });
  }

  private average(values: number[]): number | undefined {
    if (values.length === 0) return undefined;
    return values.reduce((a, b) => a + b, 0) / values.length;
  }

  private getLCPRating(value: number): 'good' | 'needs-improvement' | 'poor' {
    if (value <= 2500) return 'good';
    if (value <= 4000) return 'needs-improvement';
    return 'poor';
  }

  private getFIDRating(value: number): 'good' | 'needs-improvement' | 'poor' {
    if (value <= 100) return 'good';
    if (value <= 300) return 'needs-improvement';
    return 'poor';
  }

  private getCLSRating(value: number): 'good' | 'needs-improvement' | 'poor' {
    if (value <= 0.1) return 'good';
    if (value <= 0.25) return 'needs-improvement';
    return 'poor';
  }

  private getTTFBRating(value: number): 'good' | 'needs-improvement' | 'poor' {
    if (value <= 600) return 'good';
    if (value <= 1500) return 'needs-improvement';
    return 'poor';
  }
}

// Singleton instance
export const performanceMonitor = new PerformanceMonitor();

/**
 * Initialize performance monitoring on app startup
 */
export function initPerformanceMonitoring(): void {
  if (typeof window !== 'undefined') {
    performanceMonitor.trackWebVitals();

    // Print report on page unload (for debugging)
    window.addEventListener('beforeunload', () => {
      performanceMonitor.printReport();
    });

    // Expose to window for manual inspection
    (window as any).__performanceMonitor = performanceMonitor;

    console.log(
      '[Performance Monitor] Initialized. Access via window.__performanceMonitor'
    );
  }
}
