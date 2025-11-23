/**
 * IndexedDB Cache Utility
 *
 * High-performance caching layer for manifests and remote metadata.
 * Faster than localStorage (async, non-blocking).
 *
 * Performance Impact: ~5-10ms reads vs 300ms+ network requests
 */

interface CacheEntry<T> {
  data: T;
  timestamp: number;
  version: string;
  ttl: number; // Time to live in milliseconds
}

const DB_NAME = 'sanrats-cache';
const DB_VERSION = 1;
const MANIFEST_STORE = 'manifests';
const REMOTE_STORE = 'remotes';

class IndexedDBCache {
  private db: IDBDatabase | null = null;
  private initPromise: Promise<void> | null = null;

  /**
   * Initialize IndexedDB
   */
  private async init(): Promise<void> {
    if (this.db) return;
    if (this.initPromise) return this.initPromise;

    this.initPromise = new Promise((resolve, reject) => {
      const request = indexedDB.open(DB_NAME, DB_VERSION);

      request.onerror = () => reject(request.error);
      request.onsuccess = () => {
        this.db = request.result;
        resolve();
      };

      request.onupgradeneeded = (event) => {
        const db = (event.target as IDBOpenDBRequest).result;

        // Create manifest store
        if (!db.objectStoreNames.contains(MANIFEST_STORE)) {
          db.createObjectStore(MANIFEST_STORE, { keyPath: 'tenantId' });
        }

        // Create remote store
        if (!db.objectStoreNames.contains(REMOTE_STORE)) {
          db.createObjectStore(REMOTE_STORE, { keyPath: 'url' });
        }
      };
    });

    return this.initPromise;
  }

  /**
   * Set manifest in cache
   */
  async setManifest<T>(tenantId: string, data: T, version: string, ttl: number = 3600000): Promise<void> {
    await this.init();
    if (!this.db) throw new Error('IndexedDB not initialized');

    const entry: CacheEntry<T> = {
      data,
      timestamp: Date.now(),
      version,
      ttl,
    };

    return new Promise((resolve, reject) => {
      const transaction = this.db!.transaction([MANIFEST_STORE], 'readwrite');
      const store = transaction.objectStore(MANIFEST_STORE);
      const request = store.put({ tenantId, ...entry });

      request.onsuccess = () => resolve();
      request.onerror = () => reject(request.error);
    });
  }

  /**
   * Get manifest from cache
   */
  async getManifest<T>(tenantId: string): Promise<CacheEntry<T> | null> {
    await this.init();
    if (!this.db) return null;

    return new Promise((resolve, reject) => {
      const transaction = this.db!.transaction([MANIFEST_STORE], 'readonly');
      const store = transaction.objectStore(MANIFEST_STORE);
      const request = store.get(tenantId);

      request.onsuccess = () => {
        const result = request.result;
        if (!result) {
          resolve(null);
          return;
        }

        // Check if expired
        const isExpired = Date.now() - result.timestamp > result.ttl;
        if (isExpired) {
          // Clean up expired entry
          this.deleteManifest(tenantId);
          resolve(null);
          return;
        }

        resolve(result as CacheEntry<T>);
      };

      request.onerror = () => reject(request.error);
    });
  }

  /**
   * Delete manifest from cache
   */
  async deleteManifest(tenantId: string): Promise<void> {
    await this.init();
    if (!this.db) return;

    return new Promise((resolve, reject) => {
      const transaction = this.db!.transaction([MANIFEST_STORE], 'readwrite');
      const store = transaction.objectStore(MANIFEST_STORE);
      const request = store.delete(tenantId);

      request.onsuccess = () => resolve();
      request.onerror = () => reject(request.error);
    });
  }

  /**
   * Cache remote script metadata (to avoid redundant loads)
   */
  async setRemoteMetadata(url: string, metadata: any): Promise<void> {
    await this.init();
    if (!this.db) return;

    return new Promise((resolve, reject) => {
      const transaction = this.db!.transaction([REMOTE_STORE], 'readwrite');
      const store = transaction.objectStore(REMOTE_STORE);
      const request = store.put({ url, ...metadata, timestamp: Date.now() });

      request.onsuccess = () => resolve();
      request.onerror = () => reject(request.error);
    });
  }

  /**
   * Get remote script metadata
   */
  async getRemoteMetadata(url: string): Promise<any | null> {
    await this.init();
    if (!this.db) return null;

    return new Promise((resolve, reject) => {
      const transaction = this.db!.transaction([REMOTE_STORE], 'readonly');
      const store = transaction.objectStore(REMOTE_STORE);
      const request = store.get(url);

      request.onsuccess = () => resolve(request.result || null);
      request.onerror = () => reject(request.error);
    });
  }

  /**
   * Clear all caches
   */
  async clearAll(): Promise<void> {
    await this.init();
    if (!this.db) return;

    const stores = [MANIFEST_STORE, REMOTE_STORE];
    const promises = stores.map(
      (storeName) =>
        new Promise<void>((resolve, reject) => {
          const transaction = this.db!.transaction([storeName], 'readwrite');
          const store = transaction.objectStore(storeName);
          const request = store.clear();

          request.onsuccess = () => resolve();
          request.onerror = () => reject(request.error);
        })
    );

    await Promise.all(promises);
  }
}

// Export singleton instance
export const dbCache = new IndexedDBCache();
