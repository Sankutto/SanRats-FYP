package resolution

import (
	"testing"
	"time"

	"net/http/httptest"
	"sanrats-middleware/internal/models"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"github.com/stretchr/testify/assert"
)

func init() {
	gin.SetMode(gin.TestMode)
	// Logger will use default noop logger if not initialized
}

func TestExtractVersionFromURL(t *testing.T) {
	vr := &VersionResolver{}

	tests := []struct {
		name     string
		path     string
		expected string
		found    bool
	}{
		{
			name:     "Extract v2 from URL",
			path:     "/api/v2/users",
			expected: "v2",
			found:    true,
		},
		{
			name:     "Extract v2.1 from URL",
			path:     "/api/v2.1/users",
			expected: "v2.1",
			found:    true,
		},
		{
			name:     "Extract v2.1.0 from URL",
			path:     "/api/v2.1.0/users",
			expected: "v2.1.0",
			found:    true,
		},
		{
			name:     "No version in URL",
			path:     "/api/users",
			expected: "",
			found:    false,
		},
		{
			name:     "Version at end",
			path:     "/api/v3",
			expected: "v3",
			found:    true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			version, found := vr.extractVersionFromURL(tt.path)
			assert.Equal(t, tt.expected, version)
			assert.Equal(t, tt.found, found)
		})
	}
}

func TestGetCleanPath(t *testing.T) {
	vr := &VersionResolver{}

	tests := []struct {
		name     string
		path     string
		expected string
	}{
		{
			name:     "Remove v2 from path",
			path:     "/api/v2/users",
			expected: "/api/users",
		},
		{
			name:     "Remove v2.1 from path",
			path:     "/api/v2.1/users/123",
			expected: "/api/users/123",
		},
		{
			name:     "No version to remove",
			path:     "/api/users",
			expected: "/api/users",
		},
		{
			name:     "Complex path with version",
			path:     "/api/v3/users/123/orders",
			expected: "/api/users/123/orders",
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			result := vr.GetCleanPath(tt.path)
			assert.Equal(t, tt.expected, result)
		})
	}
}

func TestBuildVersionInfo(t *testing.T) {
	vr := &VersionResolver{}
	tenantID := uuid.New()

	tests := []struct {
		name          string
		version       string
		source        models.VersionSource
		expectError   bool
		expectedMajor string
		expectedMinor string
		expectedPatch string
	}{
		{
			name:          "Parse v2",
			version:       "v2",
			source:        models.VersionSourceURL,
			expectError:   false,
			expectedMajor: "2",
			expectedMinor: "0",
			expectedPatch: "0",
		},
		{
			name:          "Parse v2.1",
			version:       "v2.1",
			source:        models.VersionSourceAcceptHeader,
			expectError:   false,
			expectedMajor: "2",
			expectedMinor: "1",
			expectedPatch: "0",
		},
		{
			name:          "Parse v2.1.5",
			version:       "v2.1.5",
			source:        models.VersionSourceAPIHeader,
			expectError:   false,
			expectedMajor: "2",
			expectedMinor: "1",
			expectedPatch: "5",
		},
		{
			name:          "Parse without v prefix",
			version:       "3",
			source:        models.VersionSourceDefault,
			expectError:   false,
			expectedMajor: "3",
			expectedMinor: "0",
			expectedPatch: "0",
		},
		{
			name:        "Invalid version format",
			version:     "invalid",
			source:      models.VersionSourceURL,
			expectError: true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			info, err := vr.buildVersionInfo(tt.version, tt.source, tenantID)

			if tt.expectError {
				assert.Error(t, err)
				assert.Nil(t, info)
			} else {
				assert.NoError(t, err)
				assert.NotNil(t, info)
				assert.Equal(t, tt.expectedMajor, info.MajorVersion)
				assert.Equal(t, tt.expectedMinor, info.MinorVersion)
				assert.Equal(t, tt.expectedPatch, info.PatchVersion)
				assert.Equal(t, tt.source, info.Source)
			}
		})
	}
}

func TestResolveVersionPrecedence(t *testing.T) {
	// Create resolver without database (will skip tenant config lookup)
	vr := &VersionResolver{
		db:    nil,
		cache: nil,
	}
	tenantID := uuid.New()

	t.Run("URL takes precedence over headers", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/api/v2/users", nil)
		c.Request.Header.Set("Accept-Version", "v1")
		c.Request.Header.Set("X-API-Version", "v3")

		info, err := vr.ResolveVersion(c, tenantID)
		assert.NoError(t, err)
		assert.Equal(t, "v2", info.Version)
		assert.Equal(t, models.VersionSourceURL, info.Source)
	})

	t.Run("Accept-Version header takes precedence over X-API-Version", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/api/users", nil)
		c.Request.Header.Set("Accept-Version", "v2")
		c.Request.Header.Set("X-API-Version", "v3")

		info, err := vr.ResolveVersion(c, tenantID)
		assert.NoError(t, err)
		assert.Equal(t, "v2", info.Version)
		assert.Equal(t, models.VersionSourceAcceptHeader, info.Source)
	})

	t.Run("X-API-Version used when no URL or Accept-Version", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/api/users", nil)
		c.Request.Header.Set("X-API-Version", "v3")

		info, err := vr.ResolveVersion(c, tenantID)
		assert.NoError(t, err)
		assert.Equal(t, "v3", info.Version)
		assert.Equal(t, models.VersionSourceAPIHeader, info.Source)
	})

	t.Run("Default to v1 when no version specified", func(t *testing.T) {
		w := httptest.NewRecorder()
		c, _ := gin.CreateTestContext(w)
		c.Request = httptest.NewRequest("GET", "/api/users", nil)

		info, err := vr.ResolveVersion(c, tenantID)
		assert.NoError(t, err)
		assert.Equal(t, "v1", info.Version)
		assert.Equal(t, models.VersionSourceDefault, info.Source)
	})
}

func TestValidateVersionFormat(t *testing.T) {
	tests := []struct {
		version string
		valid   bool
	}{
		{"v1", true},
		{"v2", true},
		{"v2.1", true},
		{"v2.1.0", true},
		{"1", true},
		{"2.1", true},
		{"2.1.5", true},
		{"invalid", false},
		{"v", false},
		{"v1.2.3.4", false},
	}

	for _, tt := range tests {
		t.Run(tt.version, func(t *testing.T) {
			result := ValidateVersionFormat(tt.version)
			assert.Equal(t, tt.valid, result)
		})
	}
}

func TestCompareVersions(t *testing.T) {
	tests := []struct {
		name     string
		v1       string
		v2       string
		expected int
	}{
		{"Equal versions", "v1.0.0", "v1.0.0", 0},
		{"v1 less than v2", "v1.0.0", "v2.0.0", -1},
		{"v2 greater than v1", "v2.0.0", "v1.0.0", 1},
		{"Minor version difference", "v1.1.0", "v1.2.0", -1},
		{"Patch version difference", "v1.1.1", "v1.1.2", -1},
		{"Without v prefix", "1.0.0", "2.0.0", -1},
		{"Mixed formats", "v1", "1.0.0", 0},
		{"v2.1 vs v2.0", "v2.1", "v2.0", 1},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			result := CompareVersions(tt.v1, tt.v2)
			assert.Equal(t, tt.expected, result)
		})
	}
}

func TestVersionInfo(t *testing.T) {
	info := &models.VersionInfo{
		Version:      "v2",
		MajorVersion: "2",
		MinorVersion: "1",
		PatchVersion: "0",
		Source:       models.VersionSourceURL,
		IsDeprecated: false,
		Features:     []string{"pagination", "filtering"},
	}

	assert.Equal(t, "v2", info.Version)
	assert.Equal(t, "2", info.MajorVersion)
	assert.False(t, info.IsDeprecated)
	assert.Len(t, info.Features, 2)
	assert.Contains(t, info.Features, "pagination")
}

func TestTenantVersionConfig(t *testing.T) {
	config := &models.TenantVersionConfig{
		ID:                  uuid.New(),
		TenantID:            uuid.New(),
		PreferredAPIVersion: "v2",
		FallbackAPIVersion:  "v1",
		EnabledFeatures:     []string{"pagination", "filtering", "sorting"},
		RolloutPercentage:   50,
		MigrationStatus:     "migrating",
		IsActive:            true,
		CreatedAt:           time.Now(),
		UpdatedAt:           time.Now(),
	}

	assert.Equal(t, "v2", config.PreferredAPIVersion)
	assert.Equal(t, "v1", config.FallbackAPIVersion)
	assert.Equal(t, 50, config.RolloutPercentage)
	assert.Equal(t, "migrating", config.MigrationStatus)
	assert.Len(t, config.EnabledFeatures, 3)
}
