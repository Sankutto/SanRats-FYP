// Package tabepm is a thin HTTP client for the TABEPM Spring service.
// Used by the gateway to mirror tenant lifecycle events into the
// canonical binding registry hosted by TABEPM.
package tabepm

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"sync"
	"time"

	"go.uber.org/zap"
)

// Client is a minimal HTTP client for the TABEPM Spring service.
type Client struct {
	baseURL    string
	httpClient *http.Client
	logger     *zap.Logger

	// Service-to-service credentials: TABEPM endpoints like
	// POST /api/v1/tenants require SUPER_ADMIN. The middleware logs in
	// once with the seeded superadmin user and caches the token.
	svcUsername string
	svcPassword string
	tokenMu     sync.Mutex
	token       string
}

// NewClient constructs a TABEPM client. baseURL is the root of the TABEPM
// service (e.g. http://tabepm-service:8085). timeoutSeconds is the per-request
// timeout. Logger is required for diagnostic output.
func NewClient(baseURL string, timeoutSeconds int, logger *zap.Logger) *Client {
	if timeoutSeconds <= 0 {
		timeoutSeconds = 5
	}
	return &Client{
		baseURL: baseURL,
		httpClient: &http.Client{
			Timeout: time.Duration(timeoutSeconds) * time.Second,
		},
		logger:      logger,
		svcUsername: "superadmin",
		svcPassword: "password123",
	}
}

// loginPayload matches TABEPM's /api/v1/auth/login request body.
type loginPayload struct {
	Username string `json:"username"`
	Password string `json:"password"`
}

// loginResponse is a permissive view over TABEPM's auth response. The
// service wraps responses in {success, message, data}; we look for the
// token under either data.accessToken or data.token.
type loginResponse struct {
	Success bool `json:"success"`
	Data    struct {
		AccessToken string `json:"accessToken"`
		Token       string `json:"token"`
	} `json:"data"`
}

// serviceToken returns a cached super-admin token, logging in lazily if
// no token is cached or if forceRefresh is true (used to retry after a 401).
func (c *Client) serviceToken(ctx context.Context, forceRefresh bool) (string, error) {
	c.tokenMu.Lock()
	defer c.tokenMu.Unlock()

	if !forceRefresh && c.token != "" {
		return c.token, nil
	}

	body, _ := json.Marshal(loginPayload{Username: c.svcUsername, Password: c.svcPassword})
	req, err := http.NewRequestWithContext(ctx, http.MethodPost, c.baseURL+"/api/v1/auth/login", bytes.NewReader(body))
	if err != nil {
		return "", fmt.Errorf("build TABEPM login request: %w", err)
	}
	req.Header.Set("Content-Type", "application/json")

	resp, err := c.httpClient.Do(req)
	if err != nil {
		return "", fmt.Errorf("call TABEPM login: %w", err)
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		respBody, _ := io.ReadAll(resp.Body)
		return "", fmt.Errorf("TABEPM login failed: status=%d body=%s", resp.StatusCode, string(respBody))
	}

	var lr loginResponse
	if err := json.NewDecoder(resp.Body).Decode(&lr); err != nil {
		return "", fmt.Errorf("decode TABEPM login response: %w", err)
	}
	tok := lr.Data.AccessToken
	if tok == "" {
		tok = lr.Data.Token
	}
	if tok == "" {
		return "", fmt.Errorf("TABEPM login returned no token")
	}
	c.token = tok
	return tok, nil
}

// CreateTenantRequest is the payload for POST /api/v1/tenants.
type CreateTenantRequest struct {
	TenantID         string                 `json:"tenantId"`
	TenantName       string                 `json:"tenantName"`
	Industry         string                 `json:"industry,omitempty"`
	SchemaName       string                 `json:"schemaName,omitempty"`
	PlanTier         string                 `json:"planTier,omitempty"`
	CustomizationKey string                 `json:"customizationKey,omitempty"`
	Config           map[string]interface{} `json:"config,omitempty"`
}

// CreateTenant mirrors a tenant into TABEPM. Returns nil on success or if the
// tenant already exists in TABEPM (HTTP 409). Returns an error on any other
// failure so callers can decide whether to abort the operation.
//
// The middleware authenticates to TABEPM as a service using the seeded
// super-admin credentials and caches the token across calls.
func (c *Client) CreateTenant(ctx context.Context, req CreateTenantRequest, performedBy string) error {
	if err := c.doCreateTenant(ctx, req, performedBy, false); err != nil {
		// On 401, refresh the token once and retry.
		if isUnauthorized(err) {
			c.logger.Info("TABEPM token expired or invalid, refreshing")
			return c.doCreateTenant(ctx, req, performedBy, true)
		}
		return err
	}
	return nil
}

func (c *Client) doCreateTenant(ctx context.Context, req CreateTenantRequest, performedBy string, forceRefresh bool) error {
	token, err := c.serviceToken(ctx, forceRefresh)
	if err != nil {
		return err
	}

	body, err := json.Marshal(req)
	if err != nil {
		return fmt.Errorf("marshal create-tenant request: %w", err)
	}

	url := c.baseURL + "/api/v1/tenants"
	httpReq, err := http.NewRequestWithContext(ctx, http.MethodPost, url, bytes.NewReader(body))
	if err != nil {
		return fmt.Errorf("build create-tenant request: %w", err)
	}
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	if performedBy != "" {
		httpReq.Header.Set("X-Performed-By", performedBy)
	}

	resp, err := c.httpClient.Do(httpReq)
	if err != nil {
		return fmt.Errorf("call TABEPM POST /api/v1/tenants: %w", err)
	}
	defer resp.Body.Close()

	if resp.StatusCode == http.StatusCreated || resp.StatusCode == http.StatusOK {
		return nil
	}
	if resp.StatusCode == http.StatusConflict {
		c.logger.Info("Tenant already exists in TABEPM, treating as success",
			zap.String("tenant_id", req.TenantID))
		return nil
	}
	if resp.StatusCode == http.StatusUnauthorized {
		return errUnauthorized
	}

	respBody, _ := io.ReadAll(resp.Body)
	return fmt.Errorf("TABEPM rejected tenant creation: status=%d body=%s", resp.StatusCode, string(respBody))
}

// errUnauthorized is a sentinel returned by doCreateTenant when TABEPM
// returns 401, so CreateTenant can refresh the token and retry.
var errUnauthorized = fmt.Errorf("tabepm: unauthorized")

func isUnauthorized(err error) bool {
	return err == errUnauthorized
}
