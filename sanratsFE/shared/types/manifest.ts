/**
 * TENANT MANIFEST SCHEMA
 *
 * This defines the contract between Component 2 (Middleware) and Component 1 (Shell).
 * The Shell is a "dumb rendering engine" that has ZERO hardcoded tenant knowledge.
 * All UI composition is driven by this manifest at runtime.
 *
 * Research Principle: Canon of Declarative Composition
 */

export type PageId = 'dashboard' | 'employees' | 'leave' | 'attendance' | 'payroll';
export type SlotId = string;

/**
 * Complete Tenant Manifest
 * This is fetched from the middleware at runtime based on current tenant
 */
export interface TenantManifest {
  tenantId: string;
  tenantName: string;
  theme?: ThemeConfig;

  // Dynamic Remote Registry - loaded at runtime, not build time
  remotes: RemoteModule[];

  // Declarative UI Composition - no if/else logic in Shell
  layout: LayoutComposition;
}

/**
 * Remote Module Definition
 * Describes a micro-frontend that can be loaded dynamically at runtime
 */
export interface RemoteModule {
  id: string;                    // Unique identifier (e.g., "tech-onboarding-v1")
  scope: string;                 // Webpack scope (e.g., "techOnboarding")
  url: string;                   // Runtime URL (e.g., "http://localhost:4001/remoteEntry.js")
  exposedModules: string[];      // Available components (e.g., ["./OnboardingWorkflow"])
  version?: string;              // For cache busting
  customizationId?: string;      // Per-remote authorization identifier for middleware
  apiVersion?: string;           // API version for versioned routing (defaults to '1.0.0')
}

/**
 * Layout Composition
 * Defines what widgets appear on which pages and in which slots
 */
export interface LayoutComposition {
  // Map of page -> slots -> components
  pages: Record<PageId, PageComposition>;

  // Global slots (e.g., sidebar widgets, header widgets)
  global?: Record<SlotId, WidgetConfig[]>;
}

/**
 * Page Composition
 * Defines all slots available on a specific page
 */
export interface PageComposition {
  slots: Record<SlotId, WidgetConfig[]>;
}

/**
 * Widget Configuration
 * Describes a single widget instance to be rendered in a slot
 */
export interface WidgetConfig {
  id: string;                    // Unique widget instance ID
  remoteId: string;              // References RemoteModule.id
  module: string;                // Exposed module path (e.g., "./OnboardingWorkflow")
  props?: Record<string, any>;   // Props to pass to component
  order?: number;                // Rendering order within slot (lower = first)
  condition?: WidgetCondition;   // Optional conditional rendering
  customizationId?: string;      // Per-widget authorization identifier for middleware
  apiVersion?: string;           // API version for widget-specific calls (defaults to '1.0.0')
}

/**
 * Widget Condition
 * Optional conditions for when a widget should be rendered
 */
export interface WidgetCondition {
  type: 'feature' | 'permission' | 'custom';
  value: string;
}

/**
 * Theme Configuration
 * Optional tenant-specific theming
 */
export interface ThemeConfig {
  primaryColor: string;
  secondaryColor?: string;
  logo?: string;
  favicon?: string;
}

/**
 * Remote Component Props Interface
 * Standard props passed to all remote components
 */
export interface RemoteComponentProps {
  tenantId: string;
  [key: string]: any;
}
