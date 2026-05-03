/**
 * Dynamic Remote Loader Hook
 *
 * This hook implements TRUE RUNTIME dynamic loading of remote micro-frontends.
 * No webpack.config.js changes needed when adding new remotes.
 *
 * Research Principle: Canon of Component Fluidity
 *
 * How it works:
 * 1. Injects <script> tag dynamically for the remote's remoteEntry.js
 * 2. Uses Webpack Module Federation low-level APIs to initialize sharing
 * 3. Loads the remote module and returns the component
 *
 * This is fundamentally different from webpack.config.js remotes:
 * - Webpack config = Build-time, hardcoded, requires rebuild
 * - This hook = Runtime, dynamic, zero rebuild needed
 */

import { useEffect, useState, useCallback } from 'react';
import type { RemoteModule } from '@sanrats/types';
import { performanceMonitor } from '../utils/performanceMonitoring';

interface UseDynamicRemoteResult {
  Component: React.ComponentType<any> | null;
  loading: boolean;
  error: Error | null;
  retry: () => void;
}

// Cache for loaded scripts to avoid duplicate loading
const scriptCache = new Map<string, Promise<void>>();

// Cache for loaded remote containers
const containerCache = new Map<string, any>();

/**
 * Loads a remote entry script dynamically
 */
function loadScript(url: string): Promise<void> {
  // Return cached promise if script is already loading/loaded
  if (scriptCache.has(url)) {
    return scriptCache.get(url)!;
  }

  const promise = new Promise<void>((resolve, reject) => {
    const existingScript = document.querySelector(`script[src="${url}"]`);
    if (existingScript) {
      resolve();
      return;
    }

    const script = document.createElement('script');
    script.src = url;
    script.type = 'text/javascript';
    script.async = true;

    script.onload = () => {
      console.log(`[Dynamic Remote] Script loaded: ${url}`);
      resolve();
    };

    script.onerror = () => {
      scriptCache.delete(url); // Remove from cache on error
      reject(new Error(`Failed to load remote entry: ${url}`));
    };

    document.head.appendChild(script);
  });

  scriptCache.set(url, promise);
  return promise;
}

/**
 * Loads a remote module using Webpack Module Federation APIs
 */
async function loadRemoteModule(
  scope: string,
  module: string,
  url: string
): Promise<any> {
  const cacheKey = `${scope}::${module}`;

  // Return cached container if available
  if (containerCache.has(cacheKey)) {
    console.log(`[Dynamic Remote] Using cached module: ${cacheKey}`);
    return containerCache.get(cacheKey);
  }

  // Step 1: Load the remote entry script
  await loadScript(url);

  // Step 2: Get the container from window
  const container = (window as any)[scope];
  if (!container) {
    throw new Error(`Remote container "${scope}" not found on window. URL: ${url}`);
  }

  // Step 3: Initialize the container with shared dependencies
  // @ts-ignore - Webpack Module Federation global APIs
  await __webpack_init_sharing__('default');
  // @ts-ignore
  await container.init(__webpack_share_scopes__.default);

  console.log(`[Dynamic Remote] Container initialized: ${scope}`);

  // Step 4: Get the module factory
  const factory = await container.get(module);
  const Module = factory();

  console.log(`[Dynamic Remote] Module loaded: ${scope}${module}`);

  // Cache the loaded module
  containerCache.set(cacheKey, Module);

  return Module;
}

/**
 * Hook to dynamically load a remote component at runtime
 *
 * @param remote - RemoteModule configuration from manifest
 * @param modulePath - Module path to load (e.g., "./OnboardingWorkflow")
 *
 * @example
 * const { Component, loading, error } = useDynamicRemote(
 *   {
 *     id: 'tech-onboarding-v1',
 *     scope: 'techOnboarding',
 *     url: 'http://localhost:4001/remoteEntry.js',
 *     exposedModules: ['./OnboardingWorkflow']
 *   },
 *   './OnboardingWorkflow'
 * );
 */
export function useDynamicRemote(
  remote: RemoteModule | null,
  modulePath: string
): UseDynamicRemoteResult {
  const [component, setComponent] = useState<React.ComponentType<any> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<Error | null>(null);
  const [retryCount, setRetryCount] = useState(0);

  const loadComponent = useCallback(async () => {
    if (!remote) {
      setLoading(false);
      return;
    }

    setLoading(true);
    setError(null);

    try {
      console.log(`[Dynamic Remote] Loading: ${remote.scope}${modulePath}`);
      const startTime = performance.now();

      const Module = await loadRemoteModule(remote.scope, modulePath, remote.url);

      // Performance: Track remote load time
      const loadTime = performance.now() - startTime;
      performanceMonitor.trackRemoteLoad(remote.id, remote.url, loadTime);

      // Handle both default and named exports
      const ComponentToRender = Module.default || Module;

      if (!ComponentToRender) {
        throw new Error(
          `Module "${modulePath}" from "${remote.scope}" does not export a component`
        );
      }

      setComponent(() => ComponentToRender);
      setLoading(false);

      console.log(`[Dynamic Remote] Successfully loaded: ${remote.scope}${modulePath}`);
    } catch (err) {
      console.error(`[Dynamic Remote] Error loading ${remote.scope}${modulePath}:`, err);
      setError(err instanceof Error ? err : new Error(String(err)));
      setLoading(false);
    }
  }, [remote, modulePath, retryCount]);

  useEffect(() => {
    loadComponent();
  }, [loadComponent]);

  const retry = useCallback(() => {
    setRetryCount((prev) => prev + 1);
  }, []);

  return {
    Component: component,
    loading,
    error,
    retry,
  };
}

/**
 * Preload remote modules without rendering
 * Useful for preloading remotes on app startup
 */
export async function preloadRemote(remote: RemoteModule): Promise<void> {
  try {
    console.log(`[Dynamic Remote] Preloading: ${remote.scope}`);
    await loadScript(remote.url);

    const container = (window as any)[remote.scope];
    if (container) {
      // @ts-ignore
      await __webpack_init_sharing__('default');
      // @ts-ignore
      await container.init(__webpack_share_scopes__.default);
      console.log(`[Dynamic Remote] Preloaded: ${remote.scope}`);
    }
  } catch (error) {
    console.error(`[Dynamic Remote] Failed to preload ${remote.scope}:`, error);
  }
}
