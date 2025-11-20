package policy

import (
	"context"
	"os"
	"path/filepath"
	"sync"
	"time"

	"github.com/fsnotify/fsnotify"
	"go.uber.org/zap"
)

// HotReloader watches policy files and triggers hot-reload on changes
type HotReloader struct {
	service   *PolicyVersionService
	watcher   *fsnotify.Watcher
	policyDir string
	logger    *zap.Logger
	ctx       context.Context
	cancel    context.CancelFunc
	mu        sync.RWMutex
	debounce  time.Duration
	lastEvent map[string]time.Time
}

// NewHotReloader creates a new hot-reload mechanism
func NewHotReloader(service *PolicyVersionService, policyDir string, logger *zap.Logger) (*HotReloader, error) {
	watcher, err := fsnotify.NewWatcher()
	if err != nil {
		return nil, err
	}

	ctx, cancel := context.WithCancel(context.Background())

	hr := &HotReloader{
		service:   service,
		watcher:   watcher,
		policyDir: policyDir,
		logger:    logger,
		ctx:       ctx,
		cancel:    cancel,
		debounce:  500 * time.Millisecond, // Debounce file events
		lastEvent: make(map[string]time.Time),
	}

	// Add policy directory to watch
	if err := watcher.Add(policyDir); err != nil {
		watcher.Close()
		return nil, err
	}

	logger.Info("Hot-reload watcher initialized", zap.String("directory", policyDir))

	return hr, nil
}

// Start begins watching for file changes
func (hr *HotReloader) Start() {
	hr.logger.Info("Starting policy hot-reload watcher")

	go hr.watchLoop()
}

// watchLoop monitors file system events
func (hr *HotReloader) watchLoop() {
	for {
		select {
		case <-hr.ctx.Done():
			hr.logger.Info("Hot-reload watcher stopped")
			return

		case event, ok := <-hr.watcher.Events:
			if !ok {
				return
			}

			// Only process .rego files
			if filepath.Ext(event.Name) != ".rego" {
				continue
			}

			// Debounce events
			if hr.shouldDebounce(event.Name) {
				continue
			}

			hr.logger.Info("Policy file changed",
				zap.String("file", event.Name),
				zap.String("operation", event.Op.String()),
			)

			// Handle different event types
			if event.Op&fsnotify.Write == fsnotify.Write {
				hr.handleFileModified(event.Name)
			} else if event.Op&fsnotify.Create == fsnotify.Create {
				hr.handleFileCreated(event.Name)
			} else if event.Op&fsnotify.Remove == fsnotify.Remove {
				hr.handleFileRemoved(event.Name)
			} else if event.Op&fsnotify.Rename == fsnotify.Rename {
				hr.handleFileRenamed(event.Name)
			}

		case err, ok := <-hr.watcher.Errors:
			if !ok {
				return
			}
			hr.logger.Error("Watcher error", zap.Error(err))
		}
	}
}

// shouldDebounce checks if an event should be debounced
func (hr *HotReloader) shouldDebounce(filename string) bool {
	hr.mu.Lock()
	defer hr.mu.Unlock()

	lastTime, exists := hr.lastEvent[filename]
	now := time.Now()

	if exists && now.Sub(lastTime) < hr.debounce {
		return true // Debounce this event
	}

	hr.lastEvent[filename] = now
	return false
}

// handleFileModified handles file modification events
func (hr *HotReloader) handleFileModified(filepath string) {
	hr.logger.Info("Reloading modified policy file", zap.String("file", filepath))

	if err := hr.reloadPolicy(filepath); err != nil {
		hr.logger.Error("Failed to reload modified policy", 
			zap.String("file", filepath),
			zap.Error(err),
		)
	}
}

// handleFileCreated handles file creation events
func (hr *HotReloader) handleFileCreated(filepath string) {
	hr.logger.Info("Loading new policy file", zap.String("file", filepath))

	if err := hr.reloadPolicy(filepath); err != nil {
		hr.logger.Error("Failed to load new policy",
			zap.String("file", filepath),
			zap.Error(err),
		)
	}
}

// handleFileRemoved handles file removal events
func (hr *HotReloader) handleFileRemoved(filepath string) {
	hr.logger.Warn("Policy file removed", zap.String("file", filepath))
	
	// Extract policy name
	policyName := hr.extractPolicyName(filepath)
	
	hr.logger.Info("Policy removed from filesystem",
		zap.String("policy", policyName),
	)
	
	// In production, you might want to deactivate the policy in the database
	// For now, we just log it
}

// handleFileRenamed handles file rename events
func (hr *HotReloader) handleFileRenamed(filepath string) {
	hr.logger.Info("Policy file renamed", zap.String("file", filepath))
	
	// Treat rename as removal - the new file will trigger a Create event
	hr.handleFileRemoved(filepath)
}

// reloadPolicy reloads a policy file into the OPA engine
func (hr *HotReloader) reloadPolicy(filepath string) error {
	// Extract policy name from filename
	policyName := hr.extractPolicyName(filepath)

	// Load into OPA engine through service
	// This will validate and load the policy
	policies, err := hr.service.LoadPoliciesFromFiles()
	if err != nil {
		return err
	}

	hr.logger.Info("Policy reloaded successfully",
		zap.String("policy", policyName),
		zap.Int("total_policies", len(policies)),
	)

	return nil
}

// extractPolicyName extracts policy name from file path
func (hr *HotReloader) extractPolicyName(filePath string) string {
	base := filepath.Base(filePath)
	// Remove .rego extension
	if len(base) > 5 && base[len(base)-5:] == ".rego" {
		return base[:len(base)-5]
	}
	return base
}

// Stop stops the hot-reload watcher
func (hr *HotReloader) Stop() {
	hr.logger.Info("Stopping hot-reload watcher")
	hr.cancel()
	hr.watcher.Close()
}

// TriggerManualReload manually triggers a reload of all policies
func (hr *HotReloader) TriggerManualReload() error {
	hr.logger.Info("Manual policy reload triggered")

	policies, err := hr.service.LoadPoliciesFromFiles()
	if err != nil {
		hr.logger.Error("Manual reload failed", zap.Error(err))
		return err
	}

	hr.logger.Info("Manual reload complete",
		zap.Int("policies_loaded", len(policies)),
	)

	return nil
}

// GetWatchedFiles returns the list of currently watched policy files
func (hr *HotReloader) GetWatchedFiles() ([]string, error) {
	files := make([]string, 0)

	err := filepath.Walk(hr.policyDir, func(path string, info os.FileInfo, err error) error {
		if err != nil {
			return err
		}

		if !info.IsDir() && filepath.Ext(path) == ".rego" {
			files = append(files, path)
		}

		return nil
	})

	if err != nil {
		return nil, err
	}

	return files, nil
}

// SetDebounce sets the debounce duration for file events
func (hr *HotReloader) SetDebounce(duration time.Duration) {
	hr.mu.Lock()
	defer hr.mu.Unlock()
	hr.debounce = duration
}
