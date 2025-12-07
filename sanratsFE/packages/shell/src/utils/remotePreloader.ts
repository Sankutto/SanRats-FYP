/**
 * Remote Preloader Utility
 *
 * Aggressively preloads remote micro-frontends for near-instant page transitions.
 *
 * Strategies:
 * 1. Preload remotes on hover (predictive prefetching)
 * 2. Preload remotes for next likely page
 * 3. Prefetch scripts using <link rel="prefetch">
 *
 * Performance Impact: By the time user clicks, remote is already loaded (perceived instant)
 */

import type { RemoteModule } from '@sanrats/types';

// Track which remotes have been prefetched
const prefetchedRemotes = new Set<string>();

/**
 * Prefetch a remote's script using browser prefetch hint
 * This loads the script with low priority in the background
 */
export function prefetchRemoteScript(url: string): void {
  if (prefetchedRemotes.has(url)) {
    return; // Already prefetched
  }

  // Check if link already exists
  const existingLink = document.querySelector(`link[href="${url}"][rel="prefetch"]`);
  if (existingLink) {
    prefetchedRemotes.add(url);
    return;
  }

  // Create prefetch link
  const link = document.createElement('link');
  link.rel = 'prefetch';
  link.as = 'script';
  link.href = url;
  link.crossOrigin = 'anonymous';

  document.head.appendChild(link);
  prefetchedRemotes.add(url);

  console.log(`[Remote Preloader] Prefetched: ${url}`);
}

/**
 * Preload a remote's script immediately (high priority)
 * This is more aggressive than prefetch
 */
export function preloadRemoteScript(url: string): void {
  if (prefetchedRemotes.has(url)) {
    return; // Already loaded
  }

  // Check if link already exists
  const existingLink = document.querySelector(`link[href="${url}"][rel="preload"]`);
  if (existingLink) {
    prefetchedRemotes.add(url);
    return;
  }

  // Create preload link
  const link = document.createElement('link');
  link.rel = 'preload';
  link.as = 'script';
  link.href = url;
  link.crossOrigin = 'anonymous';

  document.head.appendChild(link);
  prefetchedRemotes.add(url);

  console.log(`[Remote Preloader] Preloaded: ${url}`);
}

/**
 * Prefetch all remotes for a given page
 */
export function prefetchPageRemotes(remotes: RemoteModule[]): void {
  remotes.forEach((remote) => {
    prefetchRemoteScript(remote.url);
  });
}

/**
 * Aggressively preload critical remotes (e.g., for dashboard)
 */
export function preloadCriticalRemotes(remotes: RemoteModule[]): void {
  remotes.forEach((remote) => {
    preloadRemoteScript(remote.url);
  });
}

/**
 * Get page-to-remote mapping for predictive prefetching
 */
export const PAGE_REMOTE_MAP: Record<string, string[]> = {
  '/': [], // Dashboard - no specific remotes
  '/employees': [
    'http://localhost:3001/remoteEntry.js', // Tech onboarding
    'http://localhost:3002/remoteEntry.js', // Healthcare license
    'http://localhost:3004/remoteEntry.js', // Manufacturing leave
  ],
  '/payroll': [
    'http://localhost:3003/remoteEntry.js', // Tech commission
  ],
  '/leave': [
    'http://localhost:3005/remoteEntry.js', // Tech project approval
  ],
  '/attendance': [],
};

/**
 * Prefetch remotes for a specific page path
 */
export function prefetchPageByPath(path: string): void {
  const remoteUrls = PAGE_REMOTE_MAP[path] || [];
  remoteUrls.forEach((url) => {
    prefetchRemoteScript(url);
  });

  console.log(`[Remote Preloader] Prefetched remotes for page: ${path}`);
}

/**
 * Prefetch remotes when user hovers over a link
 * Use this in navigation components
 */
export function createHoverPrefetchHandler(path: string): () => void {
  return () => {
    prefetchPageByPath(path);
  };
}

/**
 * Prefetch next likely pages based on user's current location
 */
export function prefetchNextLikelyPages(currentPath: string): void {
  // Predictive prefetching based on common navigation patterns
  const navigationPatterns: Record<string, string[]> = {
    '/': ['/employees', '/dashboard'], // From login, likely to go to dashboard or employees
    '/dashboard': ['/employees', '/leave'], // From dashboard, likely to check employees or leave
    '/employees': ['/payroll', '/leave'], // From employees, likely to check payroll or leave
    '/payroll': ['/employees'], // From payroll, likely to go back to employees
    '/leave': ['/employees', '/attendance'], // From leave, likely to check employees or attendance
    '/attendance': ['/employees'], // From attendance, likely to go back to employees
  };

  const nextPages = navigationPatterns[currentPath] || [];
  nextPages.forEach((page) => {
    prefetchPageByPath(page);
  });
}
