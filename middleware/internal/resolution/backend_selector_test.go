package resolution

import (
	"testing"

	"sanrats-middleware/internal/models"

	"github.com/stretchr/testify/assert"
)

func TestIsVersionCompatible(t *testing.T) {
	bs := &BackendSelector{}

	tests := []struct {
		name             string
		backendURL       string
		requestedVersion string
		expected         bool
	}{
		{
			name:             "Exact version match in URL path",
			backendURL:       "http://service.com/v2/api",
			requestedVersion: "v2",
			expected:         true,
		},
		{
			name:             "Version in subdomain prefix",
			backendURL:       "http://v2-service.example.com",
			requestedVersion: "v2",
			expected:         true,
		},
		{
			name:             "Version in subdomain suffix",
			backendURL:       "http://service-v2.example.com",
			requestedVersion: "v2",
			expected:         true,
		},
		{
			name:             "No version matches v1 default",
			backendURL:       "http://service.example.com",
			requestedVersion: "v1",
			expected:         true,
		},
		{
			name:             "No version doesn't match v2",
			backendURL:       "http://service.example.com",
			requestedVersion: "v2",
			expected:         false,
		},
		{
			name:             "Wrong version in URL",
			backendURL:       "http://service.com/v1/api",
			requestedVersion: "v2",
			expected:         false,
		},
		{
			name:             "Version at end of path",
			backendURL:       "http://service.com/api/v3",
			requestedVersion: "v3",
			expected:         true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			backend := models.Backend{
				URL: tt.backendURL,
			}
			result := bs.isVersionCompatible(backend, tt.requestedVersion)
			assert.Equal(t, tt.expected, result)
		})
	}
}

func TestFilterByVersion(t *testing.T) {
	bs := &BackendSelector{}

	backends := []models.Backend{
		{ID: "1", Name: "v1-backend", URL: "http://service-v1.com"},
		{ID: "2", Name: "v2-backend", URL: "http://service-v2.com"},
		{ID: "3", Name: "default-backend", URL: "http://service.com"},
		{ID: "4", Name: "v3-backend", URL: "http://v3-service.com"},
	}

	versionInfo := &models.VersionInfo{
		Version: "v2",
	}

	compatible := bs.filterByVersion(backends, versionInfo)

	assert.Len(t, compatible, 1)
	assert.Equal(t, "v2-backend", compatible[0].Name)
}

func TestScoreBackend(t *testing.T) {
	bs := &BackendSelector{}
	versionInfo := &models.VersionInfo{
		Version: "v2",
	}

	t.Run("High score for exact version match and healthy", func(t *testing.T) {
		backend := models.Backend{
			URL:               "http://service-v2.com",
			IsHealthy:         true,
			Weight:            10,
			ActiveConnections: 0,
			TotalRequests:     100,
			FailedRequests:    5,
		}

		score := bs.ScoreBackend(backend, versionInfo)
		assert.Greater(t, score, 150) // 100 (version) + 50 (healthy) + 25 (no connections) + 10 (weight)
	})

	t.Run("Lower score for wrong version", func(t *testing.T) {
		backend := models.Backend{
			URL:               "http://service-v1.com",
			IsHealthy:         true,
			Weight:            10,
			ActiveConnections: 0,
		}

		score := bs.ScoreBackend(backend, versionInfo)
		assert.Less(t, score, 100) // No version match bonus
	})

	t.Run("Penalty for high failure rate", func(t *testing.T) {
		backend := models.Backend{
			URL:               "http://service-v2.com",
			IsHealthy:         true,
			Weight:            10,
			ActiveConnections: 0,
			TotalRequests:     100,
			FailedRequests:    20, // 20% failure rate
		}

		score := bs.ScoreBackend(backend, versionInfo)
		// Should have penalty applied
		assert.Less(t, score, 200)
	})
}

func TestRankBackends(t *testing.T) {
	bs := &BackendSelector{}
	versionInfo := &models.VersionInfo{
		Version: "v2",
	}

	backends := []models.Backend{
		{
			ID:                "1",
			Name:              "low-score",
			URL:               "http://service-v1.com",
			Weight:            1,
			IsHealthy:         true,
			ActiveConnections: 10,
		},
		{
			ID:                "2",
			Name:              "high-score",
			URL:               "http://service-v2.com",
			Weight:            10,
			IsHealthy:         true,
			ActiveConnections: 0,
		},
		{
			ID:                "3",
			Name:              "medium-score",
			URL:               "http://service-v2.com",
			Weight:            5,
			IsHealthy:         true,
			ActiveConnections: 5,
		},
	}

	ranked := bs.RankBackends(backends, versionInfo)

	assert.Len(t, ranked, 3)
	assert.Equal(t, "high-score", ranked[0].Name, "Highest score should be first")
	assert.Equal(t, "medium-score", ranked[1].Name, "Medium score should be second")
	assert.Equal(t, "low-score", ranked[2].Name, "Lowest score should be last")
}

func TestContainsAnyVersion(t *testing.T) {
	tests := []struct {
		url      string
		expected bool
	}{
		{"http://service-v1.com", true},
		{"http://v2-service.com", true},
		{"http://service.com/v3/api", true},
		{"http://service.com", false},
		{"http://example.com/api", false},
		{"http://v5.example.com", true},
	}

	for _, tt := range tests {
		t.Run(tt.url, func(t *testing.T) {
			result := containsAnyVersion(tt.url)
			assert.Equal(t, tt.expected, result)
		})
	}
}

func TestSelectBackend(t *testing.T) {
	bs := &BackendSelector{}

	route := &models.Route{
		ID:     "route-1",
		Path:   "/api/users",
		Method: "GET",
	}

	versionInfo := &models.VersionInfo{
		Version:  "v2",
		Features: []string{},
	}

	t.Run("Returns error when route is nil", func(t *testing.T) {
		backends, err := bs.SelectBackend(nil, versionInfo)
		assert.Error(t, err)
		assert.Nil(t, backends)
	})

	t.Run("Returns error when versionInfo is nil", func(t *testing.T) {
		backends, err := bs.SelectBackend(route, nil)
		assert.Error(t, err)
		assert.Nil(t, backends)
	})
}
